package com.thoramp.data

import java.util.UUID

enum class SourceType { LOCAL, RADIO, PODCAST }

enum class PlaylistFilter { ALL, LOCAL, RADIO, PODCASTS }

data class Track(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val fileName: String = "",
    val durationMs: Long = 0L,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 44100,
    val channelCount: Int = 2,
    val mimeType: String = "",
    val folderName: String = "",
    val isStream: Boolean = false,
    val artworkUrl: String = "",
    val sourceType: SourceType = SourceType.LOCAL,
    val parentId: String = "",
    val publishedAt: Long = 0L,
    val downloadedPath: String = "",
    val played: Boolean = false
) {
    val displayLabel: String
        get() = when {
            artist.isNotBlank() && title.isNotBlank() -> "$artist - $title"
            title.isNotBlank() -> title
            fileName.isNotBlank() -> fileName.substringBeforeLast('.')
            else -> "Unknown Track"
        }

    val formattedDuration: String
        get() = if (isStream) "LIVE" else formatDuration(durationMs)

    companion object {
        fun formatDuration(ms: Long): String {
            if (ms <= 0L) return "0:00"
            val totalSeconds = ms / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%d:%02d".format(minutes, seconds)
            }
        }

        fun formatLedTimer(ms: Long, remaining: Boolean = false, totalMs: Long = 0L): String {
            val targetMs = if (remaining && totalMs > 0L) {
                (totalMs - ms).coerceAtLeast(0L)
            } else {
                ms.coerceAtLeast(0L)
            }
            val totalSeconds = targetMs / 1000L
            val minutes = (totalSeconds / 60L).coerceAtMost(99L)
            val seconds = totalSeconds % 60L
            val prefix = if (remaining && totalMs > 0L) "-" else ""
            return "%s%02d:%02d".format(prefix, minutes, seconds)
        }
    }
}
