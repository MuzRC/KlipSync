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
    val staticImageVideoBitrateBps: Int?,
    val preferLosslessImageInput: Boolean
) {
    STANDARD(
        label = "Standard",
        shortDescription = "Kualiti seimbang serba guna (bitrate automatik VBR)",
        recommendedResolution = null,
        recommendedFrameRate = null,
        targetVideoBitrateBps = null,
        staticImageVideoBitrateBps = null,
        preferLosslessImageInput = false
    ),
    SHARP_HD(
        label = "Tajam HD (Kualiti Tinggi)",
        shortDescription = "Butiran maksima & paling jernih untuk dashcam/YouTube (1080p ~11 Mbps / 720p ~6.5 Mbps VBR)",
        recommendedResolution = ExportResolution.FHD_1080P,
        recommendedFrameRate = ExportFrameRate.FPS_30,
        targetVideoBitrateBps = 11_000_000,
        staticImageVideoBitrateBps = 3_500_000,
        preferLosslessImageInput = true
    ),
    WHATSAPP_STATIC_1080P(
        label = "WhatsApp Tajam 1080p",
        shortDescription = "9:16 gambar statik & teks jelas (1080p, keyframe 10s, VBR ~400 kbps)",
        recommendedResolution = ExportResolution.FHD_1080P,
        recommendedFrameRate = ExportFrameRate.FPS_24,
        targetVideoBitrateBps = 1_500_000,
        staticImageVideoBitrateBps = 400_000,
        preferLosslessImageInput = true
    ),
    WHATSAPP_COMPACT_720P(
        label = "WhatsApp Ringan 720p",
        shortDescription = "Saiz fail paling kecil untuk WhatsApp (720p, keyframe 10s, VBR ~250 kbps)",
        recommendedResolution = ExportResolution.HD_720P,
        recommendedFrameRate = ExportFrameRate.FPS_24,
        targetVideoBitrateBps = 900_000,
        staticImageVideoBitrateBps = 250_000,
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

    /** Kadar bingkai sebenar yang digunakan semasa eksport (10 FPS khas untuk gambar statik WhatsApp). */
    fun resolveEffectiveFrameRate(isStaticImageOnlyProject: Boolean = false): Int {
        if (isStaticImageOnlyProject &&
            (qualityProfile == ExportQualityProfile.WHATSAPP_STATIC_1080P ||
                qualityProfile == ExportQualityProfile.WHATSAPP_COMPACT_720P)
        ) {
            return 10
        }
        return frameRate.fps
    }

    /** Selang keyframe (I-Frame) dalam saat; 10s untuk gambar statik bagi mengelak lambakan bingkai penuh. */
    fun resolveIFrameIntervalSeconds(isStaticImageOnlyProject: Boolean = false): Float {
        return if (isStaticImageOnlyProject) 10f else 1f
    }

    /**
     * Kekalkan mod VBR lalai pada semua profil supaya pengekod perkakasan Android
     * (contoh realme RMX3491) tidak menolak format dengan ralat Media3 code=4003.
     */
    fun shouldUseCbrBitrateMode(isStaticImageOnlyProject: Boolean = false): Boolean {
        return false
    }

    /** Kiraan bitrate video sasaran (bps) untuk pengekod dan anggaran saiz. */
    fun resolveTargetVideoBitrateBps(isStaticImageOnlyProject: Boolean = false): Int {
        customBitrateBps?.let { return it }

        if (qualityProfile == ExportQualityProfile.SHARP_HD) {
            if (isStaticImageOnlyProject) {
                return when (resolution) {
                    ExportResolution.FHD_1080P -> 3_500_000
                    ExportResolution.HD_720P -> 2_200_000
                }
            }
            val sharpBase = when (resolution) {
                ExportResolution.FHD_1080P -> 11_000_000
                ExportResolution.HD_720P -> 6_500_000
            }
            val fpsScale = (frameRate.fps.coerceIn(24, 60).toFloat() / 30f).coerceIn(0.85f, 1.5f)
            return (sharpBase * fpsScale).roundToInt().coerceIn(5_000_000, 16_000_000)
        }

        if (isStaticImageOnlyProject) {
            qualityProfile.staticImageVideoBitrateBps?.let { staticBps ->
                val adjusted = when {
                    qualityProfile == ExportQualityProfile.WHATSAPP_STATIC_1080P &&
                        resolution == ExportResolution.HD_720P -> 280_000
                    qualityProfile == ExportQualityProfile.WHATSAPP_COMPACT_720P &&
                        resolution == ExportResolution.FHD_1080P -> 350_000
                    else -> staticBps
                }
                return adjusted.coerceIn(180_000, 1_500_000)
            }
        }

        qualityProfile.targetVideoBitrateBps?.let { profileBps ->
            val resScale = when {
                qualityProfile == ExportQualityProfile.WHATSAPP_STATIC_1080P &&
                    resolution == ExportResolution.HD_720P -> 0.65f
                qualityProfile == ExportQualityProfile.WHATSAPP_COMPACT_720P &&
                    resolution == ExportResolution.FHD_1080P -> 1.40f
                else -> 1.0f
            }
            val fpsScale = (frameRate.fps.coerceIn(24, 60).toFloat() / 24f).coerceIn(1.0f, 1.4f)
            return (profileBps * resScale * fpsScale).roundToInt().coerceIn(500_000, 3_000_000)
        }

        val base = when (resolution) {
            ExportResolution.FHD_1080P -> if (isStaticImageOnlyProject) 1_200_000 else 5_500_000
            ExportResolution.HD_720P -> if (isStaticImageOnlyProject) 800_000 else 3_200_000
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
