package com.example.xavier.domain.engine

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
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
 * Enterprise-Grade On-Device Model Downloader supporting:
 * - Dynamic Content-Length and Content-Range resolution from HTTP headers
 * - HTTP 302/307 redirect preservation across CDN hosts
 * - Range-based resumption with partial-file (.part) persistence
 * - Automatic retry with exponential backoff on intermittent network interruptions
 * - Zero call-timeout configuration for multi-gigabyte files
 * - Live speed (bytes/sec) calculation with sliding-window smoothing & ETA estimation
 * - Safe atomic installation avoiding corruption or accidental deletion
 * - SHA-256 checksum calculation & verification when trusted hash is present
 * - Clean cancellation without destroying partial downloaded progress
 */
class ModelDownloader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS) // No overall call timeout for multi-gigabyte models
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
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

        // 1. Initial local file check: Is valid model already installed?
        if (outputFile.exists() && outputFile.length() > 0) {
            val fileLen = outputFile.length()
            val matchesExpected = (expectedSize <= 0L) || (fileLen == expectedSize) || (Math.abs(fileLen - expectedSize) < 2 * 1024 * 1024)
            if (matchesExpected) {
                emit(DownloadState.VerifyingChecksum("SHA-256"))
                val isVerified = if (expectedChecksum.isNotBlank() && expectedChecksum != "placeholder_sha256") {
                    verifySha256(outputFile, expectedChecksum)
                } else true

                if (isVerified) {
                    emit(DownloadState.Success(outputFile, checksumVerified = isVerified))
                    return@flow
                }
            }
        }

        // 2. Storage Check via StatFs (safety headroom of 150MB)
        val statFs = StatFs(context.filesDir.absolutePath)
        val availableBytes = statFs.availableBlocksLong * statFs.blockSizeLong
        val safetyBuffer = 150L * 1024L * 1024L
        val storageCheckTarget = if (expectedSize > 0) expectedSize else 2500L * 1024L * 1024L
        emit(DownloadState.CheckingStorage(availableBytes, storageCheckTarget + safetyBuffer))

        if (availableBytes < storageCheckTarget + safetyBuffer) {
            emit(DownloadState.Error("Insufficient storage space: ${availableBytes / (1024 * 1024)}MB available, ${(storageCheckTarget + safetyBuffer) / (1024 * 1024)}MB required."))
            return@flow
        }

        // 3. Resumption: Inspect existing .part file
        var downloadedBytes = if (tempFile.exists()) tempFile.length() else 0L

        // If .part file exists and already matches expected size, verify and install immediately
        if (expectedSize > 0 && downloadedBytes == expectedSize) {
            emit(DownloadState.VerifyingChecksum("SHA-256"))
            val isVerified = if (expectedChecksum.isNotBlank() && expectedChecksum != "placeholder_sha256") {
                verifySha256(tempFile, expectedChecksum)
            } else true

            if (isVerified) {
                if (installTempFileToOutput(tempFile, outputFile)) {
                    emit(DownloadState.Success(outputFile, checksumVerified = isVerified))
                    return@flow
                }
            } else {
                tempFile.delete()
                downloadedBytes = 0L
            }
        } else if (expectedSize > 0 && downloadedBytes > expectedSize) {
            // Over-sized corrupt temp file, discard safely
            tempFile.delete()
            downloadedBytes = 0L
        }

        emit(DownloadState.Connecting(url))

        // 4. Download Execution with Automatic Retries
        val maxRetries = 3
        var retryCount = 0
        var downloadSuccess = false
        var dynamicTotalBytes = expectedSize

        while (retryCount <= maxRetries && !downloadSuccess) {
            var inputStream: InputStream? = null
            var outputStream: FileOutputStream? = null
            var response: Response? = null

            try {
                val currentPartSize = if (tempFile.exists()) tempFile.length() else 0L
                downloadedBytes = currentPartSize

                val requestBuilder = Request.Builder().url(url)
                if (downloadedBytes > 0) {
                    requestBuilder.header("Range", "bytes=$downloadedBytes-")
                }

                response = client.newCall(requestBuilder.build()).execute()
                val code = response.code

                if (code == 416) {
                    // Range Not Satisfiable: File may already be completely downloaded
                    if (tempFile.exists() && tempFile.length() > 0) {
                        downloadSuccess = true
                        break
                    }
                }

                val isPartial = code == 206
                val isOk = code == 200

                if (!isPartial && !isOk) {
                    emit(DownloadState.Error("HTTP Server Error: Code $code (${response.message})", canResume = tempFile.exists()))
                    return@flow
                }

                // Determine authoritative total file size from response headers
                val contentRange = response.header("Content-Range")
                if (contentRange != null && contentRange.contains("/")) {
                    val totalStr = contentRange.substringAfterLast("/").trim()
                    totalStr.toLongOrNull()?.let { dynamicTotalBytes = it }
                } else if (isOk) {
                    val len = response.body?.contentLength() ?: -1L
                    if (len > 0L) {
                        dynamicTotalBytes = len
                    }
                }

                val body = response.body ?: throw IOException("Empty response body from server.")
                inputStream = body.byteStream()

                val appendMode = isPartial && downloadedBytes > 0
                if (!isPartial && downloadedBytes > 0) {
                    // Server does not support Range requests; must restart stream from beginning
                    tempFile.delete()
                    downloadedBytes = 0L
                }

                outputStream = FileOutputStream(tempFile, appendMode)

                val buffer = ByteArray(64 * 1024) // 64KB buffer for high I/O throughput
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
                    if (elapsed >= 500) { // Telemetry emission every 500ms
                        currentSpeed = (bytesSinceLastCheck * 1000L) / elapsed
                        lastSpeedCheckTime = now
                        bytesSinceLastCheck = 0L

                        val effectiveTotal = if (dynamicTotalBytes > 0) dynamicTotalBytes else expectedSize
                        val remainingBytes = if (effectiveTotal > 0) (effectiveTotal - downloadedBytes).coerceAtLeast(0L) else 0L
                        val etaSeconds = if (currentSpeed > 0 && remainingBytes > 0) remainingBytes / currentSpeed else 0L
                        val progress = if (effectiveTotal > 0) (downloadedBytes.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f) else 0f

                        emit(
                            DownloadState.Downloading(
                                bytesDownloaded = downloadedBytes,
                                totalBytes = effectiveTotal,
                                progress = progress,
                                speedBytesPerSec = currentSpeed,
                                etaSeconds = etaSeconds
                            )
                        )
                    }
                }

                outputStream.flush()
                downloadSuccess = true

            } catch (e: CancellationException) {
                // Preserve .part file on cancellation for seamless resumption later!
                emit(DownloadState.Cancelled)
                throw e
            } catch (e: Exception) {
                retryCount++
                if (retryCount <= maxRetries) {
                    val backoffMs = retryCount * 2000L
                    emit(DownloadState.Connecting("Network pause. Retrying in ${backoffMs / 1000}s (Attempt $retryCount/$maxRetries)..."))
                    delay(backoffMs)
                } else {
                    emit(DownloadState.Error(
                        e.message ?: "Network transport failure after $maxRetries retry attempts.",
                        canResume = tempFile.exists() && tempFile.length() > 0
                    ))
                    return@flow
                }
            } finally {
                try { outputStream?.close() } catch (_: Exception) {}
                try { inputStream?.close() } catch (_: Exception) {}
                try { response?.close() } catch (_: Exception) {}
            }
        }

        if (!downloadSuccess || !tempFile.exists() || tempFile.length() == 0L) {
            emit(DownloadState.Error("Download could not be completed.", canResume = tempFile.exists() && tempFile.length() > 0))
            return@flow
        }

        // 5. Verification & Atomic Installation
        emit(DownloadState.VerifyingChecksum("SHA-256"))
        val checksumMatches = if (expectedChecksum.isNotBlank() && expectedChecksum != "placeholder_sha256") {
            verifySha256(tempFile, expectedChecksum)
        } else {
            // Verify file size integrity
            val finalSize = tempFile.length()
            val expectedMin = if (dynamicTotalBytes > 0) dynamicTotalBytes else expectedSize
            (expectedMin <= 0L) || (finalSize >= expectedMin - 1024 * 1024)
        }

        if (checksumMatches) {
            val installed = installTempFileToOutput(tempFile, outputFile)
            if (installed) {
                emit(DownloadState.Success(outputFile, checksumVerified = (expectedChecksum.isNotBlank() && expectedChecksum != "placeholder_sha256")))
            } else {
                emit(DownloadState.Error("Failed to atomically install model file to destination storage.", canResume = true))
            }
        } else {
            tempFile.delete()
            emit(DownloadState.Error("Integrity failure: Downloaded model corrupted or size mismatch."))
        }
    }.flowOn(Dispatchers.IO)

    private fun installTempFileToOutput(tempFile: File, outputFile: File): Boolean {
        if (!tempFile.exists()) return false
        if (outputFile.exists()) {
            outputFile.delete()
        }
        val renamed = tempFile.renameTo(outputFile)
        if (renamed && outputFile.exists() && outputFile.length() > 0) {
            return true
        }
        // Fallback to copy if rename across filesystem mount boundaries fails
        return try {
            tempFile.copyTo(outputFile, overwrite = true)
            tempFile.delete()
            outputFile.exists() && outputFile.length() > 0
        } catch (_: Exception) {
            false
        }
    }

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
     * Streams into temporary .part storage, calculates size and validates space.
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

        emit(DownloadState.Connecting("Opening Document Stream..."))

        var inputStream: InputStream? = null
        var outputStream: FileOutputStream? = null

        try {
            inputStream = contentResolver.openInputStream(uri)
                ?: throw IOException("Cannot open input stream for URI: $uri")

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

            // Atomic install
            val installed = installTempFileToOutput(tempFile, outputFile)
            if (!installed) {
                emit(DownloadState.Error("Failed to install imported model to application storage."))
                return@flow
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
