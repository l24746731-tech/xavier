package com.example.xavier.domain.engine

import kotlin.math.max
import kotlin.math.min

data class XavierRect(
    var left: Float = 0f,
    var top: Float = 0f,
    var right: Float = 0f,
    var bottom: Float = 0f
) {
    fun centerX(): Float = (left + right) / 2f
    fun centerY(): Float = (top + bottom) / 2f
    fun width(): Float = right - left
    fun height(): Float = bottom - top

    fun offset(dx: Float, dy: Float) {
        left += dx
        right += dx
        top += dy
        bottom += dy
    }

    fun set(other: XavierRect) {
        left = other.left
        top = other.top
        right = other.right
        bottom = other.bottom
    }

    fun copyRect(): XavierRect = XavierRect(left, top, right, bottom)
}

data class TrackedDetection(
    val label: String,
    val category: String,
    val confidence: Float,
    val box: XavierRect
)

data class TrackedTarget(
    val trackId: String,
    val label: String,
    val category: String,
    var state: TrackingState,
    var currentBox: XavierRect,
    var velocityX: Float = 0f,
    var velocityY: Float = 0f,
    val trajectoryHistory: MutableList<Pair<Float, Float>> = mutableListOf(),
    var framesTracked: Int = 1,
    var framesSinceLastSeen: Int = 0,
    var isSelectedTarget: Boolean = false,
    var lastSeenTimestamp: Long = System.currentTimeMillis()
) {
    val center: Pair<Float, Float>
        get() = Pair(currentBox.centerX(), currentBox.centerY())
}

/**
 * High-performance Persistent Multi-Object Tracker.
 * Implements:
 * - Spatial IoU (Intersection-over-Union) & Centroid distance association
 * - Linear velocity smoothing (Kalman-like prediction)
 * - State machine: TENTATIVE -> CONFIRMED -> LOST -> REACQUIRED -> REMOVED
 * - Trajectory history trail
 * - Target selection for autonomous servo / robot tracking
 */
class ObjectTracker(
    private val iouThreshold: Float = 0.25f,
    private val maxCentroidDistance: Float = 0.25f,
    private val tentativeThresholdFrames: Int = 2,
    private val maxLostFrames: Int = 10,
    private val maxPruneFrames: Int = 30
) {
    private val activeTracks = mutableListOf<TrackedTarget>()
    private var trackCounter = 1
    private var selectedTrackId: String? = null

    fun getActiveTracks(): List<TrackedTarget> {
        return activeTracks.filter { it.state != TrackingState.REMOVED }
    }

    fun setSelectedTarget(trackId: String?) {
        selectedTrackId = trackId
        activeTracks.forEach { it.isSelectedTarget = (it.trackId == trackId) }
    }

    fun clear() {
        activeTracks.clear()
        selectedTrackId = null
    }

    /**
     * Updates tracks across consecutive frames.
     * @param detections Newly detected objects in the current frame.
     * @param dtSeconds Elapsed time since last frame in seconds.
     */
    @Synchronized
    fun update(detections: List<TrackedDetection>, dtSeconds: Float = 0.033f): List<TrackedTarget> {
        val now = System.currentTimeMillis()
        val safeDt = if (dtSeconds > 0.001f) dtSeconds else 0.033f

        // 1. Predict track positions based on velocity
        for (track in activeTracks) {
            if (track.state != TrackingState.REMOVED) {
                val dx = track.velocityX * safeDt
                val dy = track.velocityY * safeDt
                track.currentBox.offset(dx, dy)
            }
        }

        // 2. Associate detections to existing tracks
        val unmatchedDetections = detections.toMutableList()
        val matchedTracks = mutableSetOf<TrackedTarget>()

        for (track in activeTracks) {
            if (track.state == TrackingState.REMOVED) continue

            var bestMatch: TrackedDetection? = null
            var bestScore = 0f

            for (detection in unmatchedDetections) {
                val iou = calculateIoU(track.currentBox, detection.box)
                val dist = calculateCentroidDistance(track.currentBox, detection.box)
                val labelMatchBonus = if (track.label.equals(detection.label, ignoreCase = true)) 0.3f else 0.0f
                val score = iou + (1f - dist.coerceIn(0f, 1f)) * 0.4f + labelMatchBonus

                if ((iou >= iouThreshold || dist <= maxCentroidDistance) && score > bestScore) {
                    bestScore = score
                    bestMatch = detection
                }
            }

            if (bestMatch != null) {
                // Update track with new measurement
                val oldCenterX = track.currentBox.centerX()
                val oldCenterY = track.currentBox.centerY()

                val newCenterX = bestMatch.box.centerX()
                val newCenterY = bestMatch.box.centerY()

                val measuredVx = (newCenterX - oldCenterX) / safeDt
                val measuredVy = (newCenterY - oldCenterY) / safeDt

                // Velocity smoothing (alpha = 0.6)
                track.velocityX = 0.6f * measuredVx + 0.4f * track.velocityX
                track.velocityY = 0.6f * measuredVy + 0.4f * track.velocityY

                track.currentBox.set(bestMatch.box)
                track.trajectoryHistory.add(Pair(newCenterX, newCenterY))
                if (track.trajectoryHistory.size > 20) {
                    track.trajectoryHistory.removeAt(0)
                }

                track.framesTracked++
                track.framesSinceLastSeen = 0
                track.lastSeenTimestamp = now

                // State transitions
                track.state = when (track.state) {
                    TrackingState.TENTATIVE -> {
                        if (track.framesTracked >= tentativeThresholdFrames) TrackingState.CONFIRMED else TrackingState.TENTATIVE
                    }
                    TrackingState.LOST -> TrackingState.REACQUIRED
                    TrackingState.REACQUIRED -> TrackingState.CONFIRMED
                    else -> TrackingState.CONFIRMED
                }

                matchedTracks.add(track)
                unmatchedDetections.remove(bestMatch)
            }
        }

        // 3. Handle unmatched active tracks (missing in this frame)
        for (track in activeTracks) {
            if (track.state == TrackingState.REMOVED || matchedTracks.contains(track)) continue

            track.framesSinceLastSeen++
            if (track.framesSinceLastSeen >= maxPruneFrames) {
                track.state = TrackingState.REMOVED
            } else if (track.framesSinceLastSeen >= maxLostFrames) {
                track.state = TrackingState.LOST
            }
        }

        // 4. Create new tentative tracks for unmatched detections
        for (detection in unmatchedDetections) {
            val newTrackId = "TRK-%03d".format(trackCounter++)
            val newTrack = TrackedTarget(
                trackId = newTrackId,
                label = detection.label,
                category = detection.category,
                state = TrackingState.TENTATIVE,
                currentBox = detection.box.copyRect(),
                velocityX = 0f,
                velocityY = 0f,
                isSelectedTarget = (newTrackId == selectedTrackId),
                lastSeenTimestamp = now
            ).apply {
                trajectoryHistory.add(center)
            }
            activeTracks.add(newTrack)
        }

        // 5. Cleanup dead tracks
        activeTracks.removeAll { it.state == TrackingState.REMOVED }

        return getActiveTracks()
    }

    private fun calculateIoU(a: XavierRect, b: XavierRect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)

        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        val areaA = max(0f, a.width()) * max(0f, a.height())
        val areaB = max(0f, b.width()) * max(0f, b.height())

        val unionArea = areaA + areaB - interArea
        return if (unionArea > 0f) interArea / unionArea else 0f
    }

    private fun calculateCentroidDistance(a: XavierRect, b: XavierRect): Float {
        val dx = a.centerX() - b.centerX()
        val dy = a.centerY() - b.centerY()
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}
