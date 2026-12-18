package com.example.data.model

enum class TrackSourceType {
    BUILTIN_STEM,
    LOCAL_AUDIO,
    LOCAL_VIDEO;

    companion object {
        fun fromRaw(raw: String?): TrackSourceType =
            entries.firstOrNull { it.name == raw } ?: BUILTIN_STEM
    }
}

enum class VjPreset {
    CYBER_TUNNEL,
    NEON_PULSE_GRID,
    LIQUID_PRISM,
    LASER_MATRIX,
    VINYL_STROBE,
    WAVE_HORIZON;

    companion object {
        fun fromRaw(raw: String?): VjPreset =
            entries.firstOrNull { it.name == raw } ?: CYBER_TUNNEL
    }
}

data class HotCuePoint(
    val index: Long = 0L,
    val positionMs: Long = 0L,
    val label: String = "",
    val colorHex: String = "#00E5FF"
)

data class SavedLoop(
    val index: Long = 0L,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val beats: Long = 4L,
    val label: String = "LOOP"
)

data class CloudTrack(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val genre: String = "",
    val sourceType: String = TrackSourceType.BUILTIN_STEM.name,
    val mediaUri: String? = null,
    val builtinAssetId: String? = null,
    val artworkKey: String = "cover_1",
    val vjPreset: String = VjPreset.CYBER_TUNNEL.name,
    val durationMs: Long = 180_000L,
    val bpm: Double = 126.0,
    val musicalKey: String = "A minor",
    val camelotCode: String = "8A",
    val beatGridOffsetMs: Long = 0L,
    val autoGainDb: Double = 0.0,
    val waveformBands: String = "",
    val hotCues: List<HotCuePoint> = emptyList(),
    val savedLoops: List<SavedLoop> = emptyList(),
    val playCount: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun resolvedSourceType(): TrackSourceType = TrackSourceType.fromRaw(sourceType)
    fun resolvedVjPreset(): VjPreset = VjPreset.fromRaw(vjPreset)
}

data class CloudPlaylist(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val trackIds: List<String> = emptyList(),
    val automixEnabled: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class RecordedMix(
    val id: String = "",
    val title: String = "",
    val durationMs: Long = 0L,
    val averageBpm: Double = 126.0,
    val trackTitles: List<String> = emptyList(),
    val localWavPath: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)
