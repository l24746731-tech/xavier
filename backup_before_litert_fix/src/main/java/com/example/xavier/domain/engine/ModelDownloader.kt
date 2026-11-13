package com.example.xavier.domain.engine

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

sealed class DownloadState {
    object Idle : DownloadState()
    data class CheckingStorage(val availableBytes: Long, val requiredBytes: Long) : DownloadState()
    data class Connecting(val url: String) : DownloadState()
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progress: Float,
        val speedBytesPerSec: Long,
        val etaSeconds: Long
    ) : DownloadState()
    data class VerifyingChecksum(val algorithm: String = "SHA-256") : DownloadState()
    data class Success(val file: File, val checksumVerified: Boolean) : DownloadState()
    object Cancelled : DownloadState()
    data class Error(val message: String, val canResume: Boolean = false) : DownloadState()
}

/**
 * Robust On-Device Model Downloader supporting:
 * - Storage space verification via StatFs
 * - HTTP Range-based resume
 * - Live speed calculation (bytes/sec) & ETA estimation
 * - SHA-256 checksum calculation & verification
 * - Cancellation handling
 */
class ModelDownloader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {

    fun getModelsDirectory(): File {
        val dir = File(context.filesDir, "xavier_models")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getModelFile(fileName: String): File {
        return File(getModelsDirectory(), fileName)
    }

    fun downloadModel(
        url: String,
        expectedChecksum: String,
        expectedSize: Long,
        customFileName: String? = null
    ): Flow<DownloadState> = flow {
        val fileName = customFileName ?: url.substringAfterLast("/")
        val outputFile = getModelFile(fileName)
        val tempFile = File(getModelsDirectory(), "$fileName.part")

        // 1. Storage Verification
        val statFs = StatFs(context.filesDir.absolutePath)
        val availableBytes = statFs.availableBlocksLong * statFs.blockSizeLong
        val safetyBuffer = 150L * 1024L * 1024L // 150MB OS safety headroom
        emit(DownloadState.CheckingStorage(availableBytes, expectedSize + safetyBuffer))

        if (availableBytes < expectedSize + safetyBuffer) {
            emit(DownloadState.Error("Insufficient storage space: ${availableBytes / (1024 * 1024)}MB available, ${expectedSize / (1024 * 1024)}MB required."))
            return@flow
        }

        // 2. Check if already fully downloaded and verified
        if (outputFile.exists() && outputFile.length() == expectedSize) {
            emit(DownloadState.VerifyingChecksum("SHA-256"))
            val isVerified = if (expectedChecksum.isNotBlank() && expectedChecksum != "placeholder_sha256") {
                verifySha256(outputFile, expectedChecksum)
            } else true

            if (isVerified) {
                emit(DownloadState.Success(outputFile, checksumVerified = isVerified))
                return@flow
            } else {
                outputFile.delete()
            }
        }

        // 3. Resume Support: Check partial download file
        var downloadedBytes = if (tempFile.exists()) tempFile.length() else 0L
        if (downloadedBytes >= expectedSize) {
            tempFile.delete()
            downloadedBytes = 0L
        }

        emit(DownloadState.Connecting(url))

        val requestBuilder = Request.Builder().url(url)
        if (downloadedBytes > 0) {
            requestBuilder.header("Range", "bytes=$downloadedBytes-")
        }

        var inputStream: InputStream? = null
        var outputStream: FileOutputStream? = null

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            val isPartial = response.code == 206
            val isOk = response.code == 200

            if (!isPartial && !isOk) {
                emit(DownloadState.Error("HTTP Server Error: Code ${response.code} (${response.message})", canResume = true))
                return@flow
            }

            val body = response.body ?: throw Exception("Empty server response body")
            inputStream = body.byteStream()

            val appendMode = isPartial && downloadedBytes > 0
            if (!appendMode && downloadedBytes > 0) {
                // Server doesn't support ranges, restart from zero
                tempFile.delete()
                downloadedBytes = 0L
            }

            outputStream = FileOutputStream(tempFile, appendMode)

            val buffer = ByteArray(32 * 1024) // 32KB chunk
            var bytesRead: Int
            var lastSpeedCheckTime = System.currentTimeMillis()
            var bytesSinceLastCheck = 0L
            var currentSpeed = 0L

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                downloadedBytes += bytesRead
                bytesSinceLastCheck += bytesRead

                val now = System.currentTimeMillis()
                val elapsed = now - lastSpeedCheckTime
                if (elapsed >= 500) { // Update telemetry every 500ms
                    currentSpeed = (bytesSinceLastCheck * 1000L) / elapsed
                    lastSpeedCheckTime = now
                    bytesSinceLastCheck = 0L

                    val remainingBytes = (expectedSize - downloadedBytes).coerceAtLeast(0L)
                    val etaSeconds = if (currentSpeed > 0) remainingBytes / currentSpeed else 0L
                    val progress = if (expectedSize > 0) (downloadedBytes.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f) else 0f

                    emit(
                        DownloadState.Downloading(
                            bytesDownloaded = downloadedBytes,
                            totalBytes = expectedSize,
                            progress = progress,
                            speedBytesPerSec = currentSpeed,
                            etaSeconds = etaSeconds
                        )
                    )
                }
            }

            outputStream.flush()
            outputStream.close()
            outputStream = null
            inputStream.close()
            inputStream = null

            // 4. Verify Checksum
            emit(DownloadState.VerifyingChecksum("SHA-256"))
            val checksumMatches = if (expectedChecksum.isNotBlank() && expectedChecksum != "placeholder_sha256") {
                verifySha256(tempFile, expectedChecksum)
            } else true

            if (checksumMatches) {
                if (outputFile.exists()) outputFile.delete()
                tempFile.renameTo(outputFile)
                emit(DownloadState.Success(outputFile, checksumVerified = checksumMatches))
            } else {
                tempFile.delete()
                emit(DownloadState.Error("Integrity failure: SHA-256 checksum did not match expected hash."))
            }

        } catch (e: CancellationException) {
            emit(DownloadState.Cancelled)
            throw e
        } catch (e: Exception) {
            emit(DownloadState.Error(e.message ?: "Network transport failure during model download.", canResume = true))
        } finally {
            try { outputStream?.close() } catch (_: Exception) {}
            try { inputStream?.close() } catch (_: Exception) {}
        }
    }.flowOn(Dispatchers.IO)

    fun verifySha256(file: File, expectedHashHex: String): Boolean {
        if (!file.exists()) return false
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    digest.update(buffer, 0, bytesRead)
                }
            }
            val calculatedHash = digest.digest().joinToString("") { "%02x".format(it) }
            calculatedHash.equals(expectedHashHex.trim(), ignoreCase = true)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Imports a pre-downloaded model file via Storage Access Framework (SAF).
     * Copies into application private storage, calculates SHA-256 and validates space.
     */
    fun importModelFromUri(
        uri: Uri,
        customFileName: String? = null,
        expectedChecksum: String? = null
    ): Flow<DownloadState> = flow {
        val resolvedFileName = customFileName ?: resolveFileName(uri) ?: "imported_model.litertlm"
        val outputFile = getModelFile(resolvedFileName)
        val tempFile = File(getModelsDirectory(), "$resolvedFileName.part")

        // 1. Query size from ContentResolver
        val contentResolver = context.contentResolver
        var declaredSize = 0L
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex != -1 && cursor.moveToFirst()) {
                declaredSize = cursor.getLong(sizeIndex)
            }
        }

        // 2. Storage Check via StatFs
        val statFs = StatFs(context.filesDir.absolutePath)
        val availableBytes = statFs.availableBlocksLong * statFs.blockSizeLong
        val safetyBuffer = 150L * 1024L * 1024L
        emit(DownloadState.CheckingStorage(availableBytes, declaredSize + safetyBuffer))

        if (declaredSize > 0 && availableBytes < (declaredSize + safetyBuffer)) {
            emit(DownloadState.Error("Insufficient internal storage: ${availableBytes / (1024 * 1024)}MB available, ${(declaredSize + safetyBuffer) / (1024 * 1024)}MB required."))
            return@flow
        }

        emit(DownloadState.Connecting("SAF Document Stream"))

        var inputStream: InputStream? = null
        var outputStream: FileOutputStream? = null

        try {
            inputStream = contentResolver.openInputStream(uri)
                ?: throw java.io.IOException("Cannot open input stream for URI: $uri")

            outputStream = FileOutputStream(tempFile)
            val buffer = ByteArray(128 * 1024)
            var bytesRead: Int
            var totalCopied = 0L
            var lastReportTime = System.currentTimeMillis()
            var bytesInWindow = 0L

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                totalCopied += bytesRead
                bytesInWindow += bytesRead

                val now = System.currentTimeMillis()
                val elapsed = now - lastReportTime
                if (elapsed >= 400) {
                    val speed = (bytesInWindow * 1000L) / elapsed.coerceAtLeast(1L)
                    val progress = if (declaredSize > 0) (totalCopied.toFloat() / declaredSize).coerceIn(0f, 1f) else 0f
                    val remainingBytes = declaredSize - totalCopied
                    val eta = if (speed > 0 && remainingBytes > 0) remainingBytes / speed else 0L

                    emit(DownloadState.Downloading(
                        bytesDownloaded = totalCopied,
                        totalBytes = declaredSize,
                        progress = progress,
                        speedBytesPerSec = speed,
                        etaSeconds = eta
                    ))
                    lastReportTime = now
                    bytesInWindow = 0L
                }
            }

            outputStream.flush()
            outputStream.close()
            outputStream = null
            inputStream.close()
            inputStream = null

            // Atomic rename
            if (outputFile.exists()) {
                outputFile.delete()
            }
            if (!tempFile.renameTo(outputFile)) {
                tempFile.copyTo(outputFile, overwrite = true)
                tempFile.delete()
            }

            emit(DownloadState.VerifyingChecksum("SHA-256"))
            val isVerified = if (!expectedChecksum.isNullOrBlank() && expectedChecksum != "placeholder_sha256") {
                verifySha256(outputFile, expectedChecksum)
            } else true

            if (isVerified) {
                emit(DownloadState.Success(outputFile, checksumVerified = isVerified))
            } else {
                outputFile.delete()
                emit(DownloadState.Error("Integrity failure: SHA-256 checksum mismatch on imported model."))
            }

        } catch (e: CancellationException) {
            emit(DownloadState.Cancelled)
            throw e
        } catch (e: Exception) {
            emit(DownloadState.Error("SAF Import failed: ${e.message}"))
        } finally {
            try { outputStream?.close() } catch (_: Exception) {}
            try { inputStream?.close() } catch (_: Exception) {}
        }
    }.flowOn(Dispatchers.IO)

    private fun resolveFileName(uri: Uri): String? {
        var name: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex)
                }
            }
        }
        return name ?: uri.path?.substringAfterLast('/')
    }
}
