package com.muzrc.klipsync.model

import kotlin.math.roundToInt

enum class ExportResolution(
    val label: String,
    val shortEdgePx: Int
) {
    HD_720P("720p HD (Pantas)", 720),
    FHD_1080P("1080p Full HD", 1080)
}

enum class ExportFrameRate(val label: String, val fps: Int) {
    FPS_24("24 FPS (Sinematik)", 24),
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS", 60)
}

enum class ExportQualityProfile(
    val label: String,
    val shortDescription: String,
    val recommendedResolution: ExportResolution?,
    val recommendedFrameRate: ExportFrameRate?,
    val targetVideoBitrateBps: Int?,
    val preferLosslessImageInput: Boolean
) {
    STANDARD(
        label = "Standard",
        shortDescription = "Kualiti penuh serba guna (bitrate automatik)",
        recommendedResolution = null,
        recommendedFrameRate = null,
        targetVideoBitrateBps = null,
        preferLosslessImageInput = false
    ),
    WHATSAPP_STATIC_1080P(
        label = "WhatsApp Tajam 1080p",
        shortDescription = "9:16 gambar statik & teks jelas, saiz mampat",
        recommendedResolution = ExportResolution.FHD_1080P,
        recommendedFrameRate = ExportFrameRate.FPS_24,
        targetVideoBitrateBps = 1_200_000,
        preferLosslessImageInput = true
    ),
    WHATSAPP_COMPACT_720P(
        label = "WhatsApp Ringan 720p",
        shortDescription = "Saiz fail paling kecil, cepat dihantar di WhatsApp",
        recommendedResolution = ExportResolution.HD_720P,
        recommendedFrameRate = ExportFrameRate.FPS_24,
        targetVideoBitrateBps = 750_000,
        preferLosslessImageInput = true
    )
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val frameRate: ExportFrameRate = ExportFrameRate.FPS_30,
    /** Bitrate khusus dalam bps; null = auto kira berdasarkan profil, resolusi & FPS. */
    val customBitrateBps: Int? = null,
    val qualityProfile: ExportQualityProfile = ExportQualityProfile.STANDARD
) {
    init {
        require(customBitrateBps == null || customBitrateBps > 0) {
            "customBitrateBps mesti null atau > 0 (dapat $customBitrateBps)"
        }
    }

    /** Kiraan bitrate video sasaran (bps) untuk pengekod dan anggaran saiz. */
    fun resolveTargetVideoBitrateBps(isStaticImageOnlyProject: Boolean = false): Int {
        customBitrateBps?.let { return it }

        qualityProfile.targetVideoBitrateBps?.let { profileBps ->
            val resScale = when {
                qualityProfile == ExportQualityProfile.WHATSAPP_STATIC_1080P &&
                    resolution == ExportResolution.HD_720P -> 0.70f
                qualityProfile == ExportQualityProfile.WHATSAPP_COMPACT_720P &&
                    resolution == ExportResolution.FHD_1080P -> 1.35f
                else -> 1.0f
            }
            val fpsScale = (frameRate.fps.coerceIn(24, 60).toFloat() / 24f).coerceIn(1.0f, 1.4f)
            return (profileBps * resScale * fpsScale).roundToInt().coerceIn(500_000, 3_000_000)
        }

        val base = when (resolution) {
            ExportResolution.FHD_1080P -> if (isStaticImageOnlyProject) 2_800_000 else 5_500_000
            ExportResolution.HD_720P -> if (isStaticImageOnlyProject) 1_600_000 else 3_200_000
        }
        val fpsFactor = (frameRate.fps.coerceIn(24, 60).toFloat() / 30f).coerceIn(0.8f, 1.8f)
        return (base * fpsFactor).roundToInt()
    }

    /** Anggaran kasar saiz MP4 akhir dalam bait (video + audio AAC ~128 kbps). */
    fun estimateFileSizeBytes(
        durationMs: Long,
        hasAudio: Boolean = true,
        isStaticImageOnlyProject: Boolean = false
    ): Long {
        if (durationMs <= 0L) return 0L
        val videoBps = resolveTargetVideoBitrateBps(isStaticImageOnlyProject).toLong()
        val audioBps = if (hasAudio) 128_000L else 0L
        val totalBps = videoBps + audioBps
        val rawBytes = (totalBps * durationMs) / 8_000L
        return (rawBytes * 102L) / 100L
    }
}

enum class ExportStage {
    PREPARING, ENCODING, SAVING, FINALIZING
}

enum class ExportErrorCode {
    OOM,
    TIMEOUT,
    CODEC_UNSUPPORTED,
    PERMISSION_DENIED,
    STORAGE_FULL,
    UNKNOWN
}

sealed interface ExportState {
    data object Idle : ExportState

    data class Exporting(
        val progressPercent: Int,
        val stage: ExportStage = ExportStage.ENCODING
    ) : ExportState {
        init {
            require(progressPercent in 0..100) {
                "progressPercent mesti 0..100 (dapat $progressPercent)"
            }
        }
    }

    data class Success(
        val savedUriString: String,
        val durationMs: Long = 0L,
        val fileSizeBytes: Long = 0L
    ) : ExportState

    data class Error(
        val message: String,
        val errorCode: ExportErrorCode = ExportErrorCode.UNKNOWN
    ) : ExportState
}
