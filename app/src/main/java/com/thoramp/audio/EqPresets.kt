package com.thoramp.audio

data class EqPreset(
    val name: String,
    val preampDb: Float = 0f,
    val bandGainsDb: List<Float>,
    val isBuiltIn: Boolean = true
) {
    init {
        require(bandGainsDb.size == BAND_COUNT) { "EQ preset must have exactly $BAND_COUNT bands" }
    }

    companion object {
        const val BAND_COUNT = 10
        const val MIN_DB = -12f
        const val MAX_DB = 12f

        /** Classic Winamp 2.x 10-band center frequencies (Hz). */
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            60f, 170f, 310f, 600f, 1000f, 3000f, 6000f, 12000f, 14000f, 16000f
        )

        val BAND_LABELS = listOf(
            "60", "170", "310", "600", "1K", "3K", "6K", "12K", "14K", "16K"
        )

        val FLAT = EqPreset(
            name = "Flat",
            preampDb = 0f,
            bandGainsDb = List(BAND_COUNT) { 0f }
        )

        val BUILT_IN_PRESETS: List<EqPreset> = listOf(
            FLAT,
            EqPreset("Mjölnir Thunder", 1.0f, listOf(7.0f, 5.5f, 2.5f, -1.5f, -1.0f, 2.0f, 4.5f, 6.5f, 5.5f, 4.5f)),
            EqPreset("Rock", 0f, listOf(5.0f, 3.0f, -3.5f, -5.0f, -2.0f, 2.5f, 5.5f, 7.0f, 7.0f, 7.0f)),
            EqPreset("Metal", 0f, listOf(4.5f, 3.0f, 0.5f, -2.5f, -1.5f, 1.5f, 4.5f, 6.0f, 6.5f, 5.5f)),
            EqPreset("Classical", 0f, listOf(0f, 0f, 0f, 0f, 0f, 0f, -4.5f, -4.5f, -4.5f, -6.0f)),
            EqPreset("Techno", 0f, listOf(5.0f, 3.5f, 0f, -3.5f, -3.0f, 0f, 5.0f, 6.0f, 6.0f, 5.5f)),
            EqPreset("Club", 0f, listOf(0f, 0f, 5.0f, 3.5f, 3.5f, 3.5f, 2.0f, 0f, 0f, 0f)),
            EqPreset("Dance", 0f, listOf(6.0f, 4.5f, 1.5f, 0f, 0f, -3.5f, -4.5f, -4.5f, 0f, 0f)),
            EqPreset("Full Bass", 0f, listOf(-5.0f, 6.0f, 6.0f, 3.5f, 1.0f, -2.5f, -5.0f, -6.5f, -7.0f, -7.0f)),
            EqPreset("Full Bass & Treble", 0f, listOf(4.5f, 3.5f, 0f, -4.5f, -3.0f, 1.0f, 5.0f, 7.0f, 7.5f, 7.5f)),
            EqPreset("Full Treble", 0f, listOf(-6.0f, -6.0f, -6.0f, -2.5f, 1.5f, 7.0f, 10.0f, 10.0f, 10.0f, 10.5f)),
            EqPreset("Headphones", 0f, listOf(3.0f, 7.0f, 3.5f, -2.0f, -1.5f, 1.0f, 3.0f, 6.0f, 8.0f, 9.0f)),
            EqPreset("Large Hall", 0f, listOf(6.5f, 6.5f, 3.5f, 3.5f, 0f, -3.0f, -3.0f, -3.0f, 0f, 0f)),
            EqPreset("Live", 0f, listOf(-3.0f, 0f, 2.5f, 3.5f, 3.5f, 3.5f, 2.5f, 1.5f, 1.5f, 1.5f)),
            EqPreset("Party", 0f, listOf(4.5f, 4.5f, 0f, 0f, 0f, 0f, 0f, 0f, 4.5f, 4.5f)),
            EqPreset("Pop", 0f, listOf(-1.0f, 3.0f, 4.5f, 5.0f, 3.5f, -0.5f, -1.5f, -1.5f, -1.0f, -1.0f)),
            EqPreset("Reggae", 0f, listOf(0f, 0f, -0.5f, -3.5f, 0f, 4.0f, 4.0f, 0f, 0f, 0f)),
            EqPreset("Soft", 0f, listOf(3.0f, 1.0f, -0.5f, -1.5f, -0.5f, 2.5f, 5.0f, 6.0f, 7.0f, 7.5f)),
            EqPreset("Soft Rock", 0f, listOf(2.5f, 2.5f, 1.5f, -0.5f, -2.5f, -3.5f, -2.0f, -0.5f, 1.5f, 5.5f))
        )
    }
}
