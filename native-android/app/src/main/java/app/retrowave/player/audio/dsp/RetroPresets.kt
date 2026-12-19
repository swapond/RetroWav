package app.retrowave.player.audio.dsp

/**
 * Professionally voiced RETRO.WAVE preset bank preserved from the original app.
 */
object RetroPresets {
    const val DEFAULT_PRESET_ID = "cassette_1980"

    val CLEAN_PARAMS = RetroParams()

    val BUILT_IN: List<RetroPreset> = listOf(
        RetroPreset(
            id = "radio_1950",
            code = "A",
            name = "1950s Old Radio",
            shortName = "50s Radio",
            era = "1950s",
            description = "Mono AM bandwidth, vintage paper-cone resonance, gentle tube warmth, and soft analog static.",
            makeupDb = 3.8f,
            params = RetroParams(
                highPassHz = 340f,
                lowPassHz = 3400f,
                warmth = 24f,
                bassReduction = 75f,
                trebleReduction = 68f,
                speakerPeakFreq = 1450f,
                speakerPeakDb = 7.2f,
                speakerPeakQ = 1.45f,
                tapeSaturation = 42f,
                compression = 58f,
                bitDepth = 16,
                sampleRateCrush = 1,
                digitalColor = 0f,
                wow = 8f,
                flutter = 10f,
                monoMode = true,
                stereoWidth = 0f,
                ambience = 6f,
                vinylCrackle = 18f,
                tapeHiss = 34f,
                noiseIntensity = 68f
            )
        ),
        RetroPreset(
            id = "vinyl_1960",
            code = "B",
            name = "1960s Vinyl Record",
            shortName = "60s Vinyl",
            era = "1960s",
            description = "Warm analog balance, soft harmonic glow, authentic surface crackle, gentle roll-off, slight stereo narrowing.",
            makeupDb = 1.6f,
            params = RetroParams(
                highPassHz = 38f,
                lowPassHz = 11800f,
                warmth = 58f,
                bassReduction = 8f,
                trebleReduction = 26f,
                speakerPeakFreq = 950f,
                speakerPeakDb = 1.8f,
                speakerPeakQ = 0.9f,
                tapeSaturation = 30f,
                compression = 42f,
                bitDepth = 16,
                sampleRateCrush = 1,
                digitalColor = 0f,
                wow = 10f,
                flutter = 6f,
                monoMode = false,
                stereoWidth = 80f,
                ambience = 10f,
                vinylCrackle = 58f,
                tapeHiss = 14f,
                noiseIntensity = 74f
            )
        ),
        RetroPreset(
            id = "tape_1970",
            code = "C",
            name = "1970s Analog Tape",
            shortName = "70s Tape",
            era = "1970s",
            description = "Rich reel-to-reel saturation, smooth tape glue compression, warm low-mids, subtle wow and flutter.",
            makeupDb = 2.0f,
            params = RetroParams(
                highPassHz = 46f,
                lowPassHz = 10400f,
                warmth = 72f,
                bassReduction = 4f,
                trebleReduction = 32f,
                speakerPeakFreq = 1150f,
                speakerPeakDb = 1.5f,
                speakerPeakQ = 0.75f,
                tapeSaturation = 56f,
                compression = 54f,
                bitDepth = 16,
                sampleRateCrush = 1,
                digitalColor = 0f,
                wow = 28f,
                flutter = 22f,
                monoMode = false,
                stereoWidth = 94f,
                ambience = 8f,
                vinylCrackle = 0f,
                tapeHiss = 38f,
                noiseIntensity = 66f
            )
        ),
        RetroPreset(
            id = "cassette_1980",
            code = "D",
            name = "1980s Cassette",
            shortName = "80s Cassette",
            era = "1980s",
            description = "Consumer deck contour, softened transients, audible cassette hiss, mild saturation, subtle pitch drift.",
            makeupDb = 2.2f,
            params = RetroParams(
                highPassHz = 68f,
                lowPassHz = 12400f,
                warmth = 48f,
                bassReduction = 18f,
                trebleReduction = 34f,
                speakerPeakFreq = 1850f,
                speakerPeakDb = 2.6f,
                speakerPeakQ = 1.0f,
                tapeSaturation = 44f,
                compression = 48f,
                bitDepth = 16,
                sampleRateCrush = 1,
                digitalColor = 0f,
                wow = 34f,
                flutter = 30f,
                monoMode = false,
                stereoWidth = 108f,
                ambience = 10f,
                vinylCrackle = 0f,
                tapeHiss = 48f,
                noiseIntensity = 68f
            )
        ),
        RetroPreset(
            id = "cd_1990",
            code = "E",
            name = "1990s Vintage CD",
            shortName = "90s CD",
            era = "1990s",
            description = "Early digital quantization, subtle bit-depth reduction, crisp vintage DAC edge, tight dynamics.",
            makeupDb = 0.8f,
            params = RetroParams(
                highPassHz = 28f,
                lowPassHz = 16200f,
                warmth = 10f,
                bassReduction = 10f,
                trebleReduction = 8f,
                speakerPeakFreq = 2800f,
                speakerPeakDb = 2.2f,
                speakerPeakQ = 1.25f,
                tapeSaturation = 14f,
                compression = 34f,
                bitDepth = 9,
                sampleRateCrush = 2,
                digitalColor = 48f,
                wow = 0f,
                flutter = 0f,
                monoMode = false,
                stereoWidth = 112f,
                ambience = 4f,
                vinylCrackle = 0f,
                tapeHiss = 6f,
                noiseIntensity = 32f
            )
        ),
        RetroPreset(
            id = "ancient_mono",
            code = "F",
            name = "Ancient Mono Recording",
            shortName = "Ancient Mono",
            era = "1920s–40s",
            description = "Phonograph-inspired narrow bandwidth, strict mono horn resonance, strong saturation and surface crackle.",
            makeupDb = 4.8f,
            params = RetroParams(
                highPassHz = 460f,
                lowPassHz = 2550f,
                warmth = 18f,
                bassReduction = 92f,
                trebleReduction = 82f,
                speakerPeakFreq = 1120f,
                speakerPeakDb = 8.6f,
                speakerPeakQ = 1.9f,
                tapeSaturation = 66f,
                compression = 74f,
                bitDepth = 16,
                sampleRateCrush = 1,
                digitalColor = 0f,
                wow = 48f,
                flutter = 36f,
                monoMode = true,
                stereoWidth = 0f,
                ambience = 14f,
                vinylCrackle = 72f,
                tapeHiss = 44f,
                noiseIntensity = 78f
            )
        ),
        RetroPreset(
            id = "dreamy_vintage",
            code = "G",
            name = "Dreamy Vintage",
            shortName = "Dreamy",
            era = "Mellow",
            description = "Velvety rolled-off highs, warm saturated low-mids, slow hypnotic drift, and subtle stereo ambience.",
            makeupDb = 2.5f,
            params = RetroParams(
                highPassHz = 52f,
                lowPassHz = 6800f,
                warmth = 78f,
                bassReduction = 6f,
                trebleReduction = 56f,
                speakerPeakFreq = 780f,
                speakerPeakDb = 2.0f,
                speakerPeakQ = 0.7f,
                tapeSaturation = 36f,
                compression = 46f,
                bitDepth = 16,
                sampleRateCrush = 1,
                digitalColor = 0f,
                wow = 38f,
                flutter = 14f,
                monoMode = false,
                stereoWidth = 132f,
                ambience = 56f,
                vinylCrackle = 18f,
                tapeHiss = 22f,
                noiseIntensity = 52f
            )
        )
    )

    val defaultPreset: RetroPreset = BUILT_IN.first { it.id == DEFAULT_PRESET_ID }

    fun findById(id: String, customPresets: List<RetroPreset> = emptyList()): RetroPreset? {
        return BUILT_IN.firstOrNull { it.id == id } ?: customPresets.firstOrNull { it.id == id }
    }
}
