package com.thoramp.data

data class PlaylistEntry(
    val uriOrPath: String,
    val displayTitle: String = "",
    val durationSeconds: Long = 0L
)

/**
 * Strictly offline parser & writer for classic Winamp playlist formats (.m3u, .m3u8, .pls).
 */
object PlaylistCodec {

    fun writeM3u8(tracks: List<Track>): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        for (track in tracks) {
            val secs = (track.durationMs / 1000L).coerceAtLeast(0L)
            sb.appendLine("#EXTINF:$secs,${track.displayLabel}")
            sb.appendLine(track.uri)
        }
        return sb.toString()
    }

    fun parseAuto(content: String, fileName: String? = null): List<PlaylistEntry> {
        val clean = content.removePrefix("\uFEFF")
        val trimmed = clean.trimStart()
        val isPls = fileName?.endsWith(".pls", ignoreCase = true) == true ||
            trimmed.startsWith("[playlist]", ignoreCase = true)
        return if (isPls) parsePls(clean) else parseM3u(clean)
    }

    fun parseM3u(content: String): List<PlaylistEntry> {
        val clean = content.removePrefix("\uFEFF")
        val results = mutableListOf<PlaylistEntry>()
        var pendingTitle = ""
        var pendingDurationSec = 0L

        for (rawLine in clean.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = line.substringAfter(":")
                val commaIdx = payload.indexOf(',')
                if (commaIdx >= 0) {
                    pendingDurationSec = payload.substring(0, commaIdx).trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    pendingTitle = payload.substring(commaIdx + 1).trim()
                } else {
                    pendingDurationSec = payload.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    pendingTitle = ""
                }
            } else if (line.startsWith("#")) {
                continue
            } else {
                results.add(
                    PlaylistEntry(
                        uriOrPath = line,
                        displayTitle = pendingTitle,
                        durationSeconds = pendingDurationSec
                    )
                )
                pendingTitle = ""
                pendingDurationSec = 0L
            }
        }
        return results
    }

    fun parsePls(content: String): List<PlaylistEntry> {
        val clean = content.removePrefix("\uFEFF")
        val files = linkedMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        val lengths = mutableMapOf<Int, Long>()

        for (rawLine in clean.lineSequence()) {
            val line = rawLine.trim()
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()
            val lower = key.lowercase()
            when {
                lower.startsWith("file") -> {
                    key.substring(4).toIntOrNull()?.let { idx -> files[idx] = value }
                }
                lower.startsWith("title") -> {
                    key.substring(5).toIntOrNull()?.let { idx -> titles[idx] = value }
                }
                lower.startsWith("length") -> {
                    key.substring(6).toIntOrNull()?.let { idx ->
                        lengths[idx] = value.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    }
                }
            }
        }

        return files.keys.sorted().mapNotNull { idx ->
            val path = files[idx] ?: return@mapNotNull null
            PlaylistEntry(
                uriOrPath = path,
                displayTitle = titles[idx].orEmpty(),
                durationSeconds = lengths[idx] ?: 0L
            )
        }
    }
}
