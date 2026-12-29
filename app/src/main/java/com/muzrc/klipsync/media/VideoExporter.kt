// VideoExporter.kt
package com.muzrc.klipsync.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.muzrc.klipsync.model.AspectRatioPreset
import com.muzrc.klipsync.model.CameraMotionEffect
import com.muzrc.klipsync.model.CropScaleMode
import com.muzrc.klipsync.model.EditorUiState
import com.muzrc.klipsync.model.ExportErrorCode
import com.muzrc.klipsync.model.ExportStage
import com.muzrc.klipsync.model.ExportState
import com.muzrc.klipsync.model.VideoClip
import com.muzrc.klipsync.nativecore.NativeCoreBridge
import com.muzrc.klipsync.util.ExportDebugLogger
import com.muzrc.klipsync.util.GallerySaver
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

@UnstableApi
class VideoExporter(private val context: Context) {

    private data class PreparedExportImage(
        val uri: Uri,
        val mimeType: String?
    )

    fun exportProject(state: EditorUiState): Flow<ExportState> = channelFlow {
        ExportDebugLogger.init(context)
        ExportDebugLogger.log("EXPORT", "=== MULA EKSPORT BAHARU ===")
        ExportDebugLogger.log("EXPORT", ExportDebugLogger.deviceHeader())

        cleanupTempExportFiles()

        send(ExportState.Exporting(1, ExportStage.PREPARING))

        if (state.clips.isEmpty()) {
            ExportDebugLogger.logError("EXPORT", "Tiada klip video atau gambar dipilih.")
            send(ExportState.Error("Sila pilih sekurang-kurangnya satu klip video atau gambar dahulu."))
            return@channelFlow
        }

        val shortEdge = state.exportConfig.resolution.shortEdgePx
        val isStaticImageOnlyProject = state.clips.all {
            it.isImage && it.motionEffect == CameraMotionEffect.NONE
        } && !state.transitionConfig.enableFreezeFrameZoom
        val effectiveFps = state.exportConfig.resolveEffectiveFrameRate(isStaticImageOnlyProject)
        val iFrameIntervalSec = state.exportConfig.resolveIFrameIntervalSeconds(isStaticImageOnlyProject)

        val targetBitrate = state.exportConfig.resolveTargetVideoBitrateBps(
            isStaticImageOnlyProject = isStaticImageOnlyProject
        )
        val preferLosslessImageInput = state.exportConfig.qualityProfile.preferLosslessImageInput ||
            (isStaticImageOnlyProject && state.clips.size == 1)
        val totalWatchdogTimeoutMs = computeTotalWatchdogTimeoutMs(
            timelineDurationMs = state.finalTimelineDurationMs,
            shortEdge = shortEdge,
            fps = effectiveFps
        )
        val stallWatchdogTimeoutMs = 60_000L

        ExportDebugLogger.log(
            "CONFIG",
            "Profile=${state.exportConfig.qualityProfile.name}, Res=${state.exportConfig.resolution.name}, " +
                "ReqFPS=${state.exportConfig.frameRate.fps}, EffFPS=$effectiveFps, " +
                "TargetBitrate=${targetBitrate}bps, Mode=VBR, " +
                "IFrameSec=$iFrameIntervalSec, StaticOnly=$isStaticImageOnlyProject, " +
                "LosslessImg=$preferLosslessImageInput, TimelineMs=${state.finalTimelineDurationMs}, " +
                "WatchdogMs=$totalWatchdogTimeoutMs, Ratio=${state.aspectRatio.name}, " +
                "ScaleMode=${state.cropScaleMode.name}, Sharpness=${(state.colorConfig.clampedSharpness * 100f).toInt()}%, RustCore=${NativeCoreBridge.isNativeLoaded}"
        )

        val tempOutputFile = File(
            context.cacheDir,
            "klipsync_export_${System.currentTimeMillis()}.mp4"
        )

        try {
            val maxLongEdge = computeMaxImageLongEdge(shortEdge)
            ExportDebugLogger.log(
                "STEP",
                "Menyediakan klip/gambar input (shortEdge=$shortEdge, maxLongEdge=$maxLongEdge, lossless=$preferLosslessImageInput)..."
            )
            var preparedStartPct = 3
            val preparedClips = prepareCompressedClipsForExport(
                clips = state.clips,
                targetShortEdge = shortEdge,
                targetFps = effectiveFps,
                targetVideoBitrateBps = targetBitrate,
                timelineDurationMs = state.finalTimelineDurationMs,
                maxLongEdge = maxLongEdge,
                aspectRatio = state.aspectRatio,
                cropScaleMode = state.cropScaleMode,
                preferLosslessPng = preferLosslessImageInput,
                onPrepareProgress = { pct ->
                    val clamped = pct.coerceIn(2, 48)
                    if (clamped > preparedStartPct) {
                        preparedStartPct = clamped
                    }
                    trySend(ExportState.Exporting(clamped, ExportStage.PREPARING))
                }
            )
            val safeState = state.copy(clips = preparedClips)

            send(ExportState.Exporting(preparedStartPct.coerceAtLeast(3), ExportStage.ENCODING))

            val sequences = mutableListOf<EditedMediaItemSequence>()

            val videoBuilder = VideoSequenceBuilder(context)
            val videoSequence = videoBuilder.buildVideoSequence(
                clips = safeState.clips,
                transitionConfig = safeState.transitionConfig,
                colorConfig = safeState.colorConfig,
                audioConfig = safeState.audioConfig,
                aspectRatio = safeState.aspectRatio,
                cropScaleMode = safeState.cropScaleMode,
                subtitles = safeState.subtitles,
                watermarkConfig = safeState.watermarkConfig,
                exportConfig = safeState.exportConfig,
                freezeFrameExtensionMs = safeState.freezeFrameExtensionMs,
                autoLoopExtensionMs = safeState.autoLoopExtensionMs
            )

            if (videoSequence == null) {
                ExportDebugLogger.logError("STEP", "buildVideoSequence memulangkan null.")
                send(ExportState.Error("Gagal menyediakan susunan visual untuk eksport."))
                return@channelFlow
            }
            sequences.add(videoSequence)

            val musicSequence = AudioSequenceBuilder.buildMusicSequence(safeState.audioConfig)
            if (musicSequence != null) {
                sequences.add(musicSequence)
            }

            val hasOriginalVideoAudio = !safeState.audioConfig.isOriginalAudioMuted &&
                safeState.clips.any { !it.isImage }
            val shouldForceAudioTrack = (musicSequence == null && hasOriginalVideoAudio)

            val composition = Composition.Builder(sequences)
                .experimentalSetForceAudioTrack(shouldForceAudioTrack)
                .build()

            val videoEncoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(targetBitrate)
                .setiFrameIntervalSeconds(iFrameIntervalSec)
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setEnableFallback(true)
                .setRequestedVideoEncoderSettings(videoEncoderSettings)
                .build()

            val assetLoaderFactory = DefaultAssetLoaderFactory(
                context,
                DefaultDecoderFactory.Builder(context).build(),
                Clock.DEFAULT,
                DefaultMediaSourceFactory(context),
                DataSourceBitmapLoader(context)
            )

            ExportDebugLogger.log(
                "TRANSFORMER",
                "Memulakan Transformer.start() (bitrate=${targetBitrate}bps, timeout=${totalWatchdogTimeoutMs / 1000L}s)..."
            )
            val encodeBasePct = preparedStartPct.coerceIn(4, 48)
            val exportSuccess = withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<Result<Unit>> { continuation ->
                    var transformerRef: Transformer? = null
                    var progressJob: Job? = null
                    var startWatchdogJob: Job? = null

                    try {
                        val transformer = Transformer.Builder(context)
                            .setVideoMimeType(MimeTypes.VIDEO_H264)
                            .setAudioMimeType(MimeTypes.AUDIO_AAC)
                            .setAssetLoaderFactory(assetLoaderFactory)
                            .setEncoderFactory(encoderFactory)
                            .addListener(object : Transformer.Listener {
                                override fun onCompleted(
                                    composition: Composition,
                                    exportResult: ExportResult
                                ) {
                                    progressJob?.cancel()
                                    startWatchdogJob?.cancel()
                                    ExportDebugLogger.log(
                                        "TRANSFORMER",
                                        "onCompleted! durationMs=${exportResult.durationMs}, fileSize=${exportResult.fileSizeBytes}, " +
                                            "dim=${exportResult.width}x${exportResult.height}, frames=${exportResult.videoFrameCount}, " +
                                            "avgVidBps=${exportResult.averageVideoBitrate}, avgAudBps=${exportResult.averageAudioBitrate}, " +
                                            "vidEnc=${exportResult.videoEncoderName}, audEnc=${exportResult.audioEncoderName}"
                                    )
                                    if (continuation.isActive) {
                                        continuation.resume(Result.success(Unit))
                                    }
                                }

                                override fun onError(
                                    composition: Composition,
                                    exportResult: ExportResult,
                                    exportException: ExportException
                                ) {
                                    progressJob?.cancel()
                                    startWatchdogJob?.cancel()
                                    ExportDebugLogger.logError(
                                        "TRANSFORMER",
                                        "onError code=${exportException.errorCode} (${exportException.errorCodeName})",
                                        exportException
                                    )
                                    if (continuation.isActive) {
                                        continuation.resume(Result.failure(exportException))
                                    }
                                }
                            })
                            .build()

                        transformerRef = transformer

                        val progressHolder = ProgressHolder()
                        progressJob = launch {
                            var lastReportedPercent = encodeBasePct
                            var lastProgressChangeRealtimeMs = SystemClock.elapsedRealtime()
                            var lastFileSizeBytes = 0L

                            while (isActive) {
                                val now = SystemClock.elapsedRealtime()
                                var currentPercent = lastReportedPercent

                                try {
                                    val progressState = transformer.getProgress(progressHolder)
                                    if (progressState == Transformer.PROGRESS_STATE_AVAILABLE) {
                                        val mapped = encodeBasePct +
                                            ((progressHolder.progress.coerceIn(0, 100) * (98 - encodeBasePct)) / 100)
                                        val p = mapped.coerceIn(encodeBasePct, 98)
                                        if (p > currentPercent) {
                                            currentPercent = p
                                            lastProgressChangeRealtimeMs = now
                                        }
                                    }
                                } catch (_: Throwable) {
                                }

                                val curSize = if (tempOutputFile.exists()) tempOutputFile.length() else 0L
                                if (curSize > lastFileSizeBytes) {
                                    lastFileSizeBytes = curSize
                                    lastProgressChangeRealtimeMs = now
                                    if (currentPercent < (encodeBasePct + 10).coerceAtMost(58)) {
                                        currentPercent = (currentPercent + 1).coerceAtMost(58)
                                    }
                                }

                                if (currentPercent != lastReportedPercent) {
                                    lastReportedPercent = currentPercent
                                    trySend(
                                        ExportState.Exporting(lastReportedPercent, ExportStage.ENCODING)
                                    )
                                } else if (lastReportedPercent < encodeBasePct + 4 && (now - lastProgressChangeRealtimeMs) > 2000L) {
                                    lastReportedPercent += 1
                                    trySend(
                                        ExportState.Exporting(lastReportedPercent, ExportStage.ENCODING)
                                    )
                                }

                                if ((now - lastProgressChangeRealtimeMs) > stallWatchdogTimeoutMs) {
                                    ExportDebugLogger.logError(
                                        "WATCHDOG",
                                        "Timeout tiada kemajuan > ${stallWatchdogTimeoutMs / 1000L}s pada $lastReportedPercent%, fileSize=$curSize"
                                    )
                                    try {
                                        transformer.cancel()
                                    } catch (_: Throwable) {
                                    }
                                    if (continuation.isActive) {
                                        continuation.resume(
                                            Result.failure(
                                                IllegalStateException(
                                                    "Pengekod video telefon terhenti (timeout). Cuba tukar profil ke WhatsApp Ringan 720p atau 24 FPS."
                                                )
                                            )
                                        )
                                    }
                                    break
                                }

                                delay(400L)
                            }
                        }

                        startWatchdogJob = launch {
                            delay(totalWatchdogTimeoutMs)
                            if (isActive && continuation.isActive) {
                                ExportDebugLogger.logError(
                                    "WATCHDOG",
                                    "Transformer.start() melebihi had dinamik ${totalWatchdogTimeoutMs / 1000L}s"
                                )
                                try {
                                    transformerRef?.cancel()
                                } catch (_: Throwable) {
                                }
                                if (continuation.isActive) {
                                    continuation.resume(
                                        Result.failure(
                                            IllegalStateException(
                                                "Eksport mengambil masa terlalu lama (> ${totalWatchdogTimeoutMs / 1000L}s). Cuba resolusi 720p HD atau 24 FPS."
                                            )
                                        )
                                    )
                                }
                            }
                        }

                        continuation.invokeOnCancellation {
                            ExportDebugLogger.log("EXPORT", "Eksport dibatalkan oleh pengguna.")
                            progressJob?.cancel()
                            startWatchdogJob?.cancel()
                            try {
                                transformerRef?.cancel()
                            } catch (_: Throwable) {
                            }
                            transformerRef = null
                        }

                        trySend(ExportState.Exporting(encodeBasePct, ExportStage.ENCODING))
                        transformer.start(composition, tempOutputFile.absolutePath)
                    } catch (t: Throwable) {
                        progressJob?.cancel()
                        startWatchdogJob?.cancel()
                        ExportDebugLogger.logError(
                            "TRANSFORMER_INIT",
                            "Pengecualian semasa memulakan Transformer",
                            t
                        )
                        if (continuation.isActive) {
                            continuation.resume(Result.failure(t))
                        }
                    }
                }
            }

            if (exportSuccess.isSuccess && tempOutputFile.exists() && tempOutputFile.length() > 0L) {
                send(ExportState.Exporting(99, ExportStage.SAVING))
                val savedUri = GallerySaver.saveMp4ToGallery(
                    context = context,
                    sourceFile = tempOutputFile,
                    displayName = "KlipSync_${System.currentTimeMillis()}.mp4"
                )
                if (savedUri != null) {
                    val fileSizeBytes = tempOutputFile.length()
                    val sizeMb = String.format(Locale.US, "%.2f", fileSizeBytes / (1024.0 * 1024.0))
                    val durationMs = state.finalTimelineDurationMs
                    ExportDebugLogger.log(
                        "EXPORT",
                        "Berjaya disimpan ke Galeri: $savedUri (saiz=${sizeMb}MB, durasi=${durationMs}ms)"
                    )
                    send(
                        ExportState.Success(
                            savedUriString = savedUri.toString(),
                            durationMs = durationMs,
                            fileSizeBytes = fileSizeBytes
                        )
                    )
                } else {
                    ExportDebugLogger.logError(
                        "GALLERY",
                        "GallerySaver.saveMp4ToGallery memulangkan null."
                    )
                    send(ExportState.Error("Video siap diproses tetapi gagal disimpan ke Galeri."))
                }
            } else {
                val err = exportSuccess.exceptionOrNull()
                if (err is OutOfMemoryError || err?.cause is OutOfMemoryError) {
                    send(
                        ExportState.Error(
                            message = "Memori telefon tidak mencukupi untuk resolusi ini. Sila pilih 720p HD dan cuba semula.",
                            errorCode = ExportErrorCode.OOM
                        )
                    )
                } else {
                    val targetErr = err?.cause ?: err
                    val msg = targetErr?.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: targetErr?.javaClass?.simpleName
                        ?: "Ralat tidak diketahui"
                    val topFrame = targetErr?.stackTrace?.firstOrNull { frame ->
                        frame.className.contains("klipsync") || frame.className.contains("media3")
                    } ?: targetErr?.stackTrace?.firstOrNull()
                    val location = if (topFrame != null) {
                        " (${topFrame.className.substringAfterLast('.')}.${topFrame.methodName}:${topFrame.lineNumber})"
                    } else {
                        ""
                    }
                    val code = when {
                        msg.contains("timeout", ignoreCase = true) ||
                            msg.contains("terlalu lama", ignoreCase = true) -> ExportErrorCode.TIMEOUT
                        targetErr is ExportException -> ExportErrorCode.CODEC_UNSUPPORTED
                        else -> ExportErrorCode.UNKNOWN
                    }
                    send(
                        ExportState.Error(
                            message = "Eksport gagal: $msg$location — semak tab Dev Log",
                            errorCode = code
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            ExportDebugLogger.log("EXPORT", "Eksport dibatalkan.")
            throw ce
        } catch (oom: OutOfMemoryError) {
            ExportDebugLogger.logError("OOM", "OutOfMemoryError semasa eksport", oom)
            send(
                ExportState.Error(
                    message = "Memori telefon tidak mencukupi. Sila pilih 720p HD atau kurangkan bilangan gambar.",
                    errorCode = ExportErrorCode.OOM
                )
            )
        } catch (t: Throwable) {
            ExportDebugLogger.logError("FATAL", "Ralat luar jangka semasa eksport", t)
            val detail = t.localizedMessage ?: t.javaClass.simpleName
            send(ExportState.Error("Ralat eksport: $detail"))
        } finally {
            if (tempOutputFile.exists()) {
                tempOutputFile.delete()
            }
            cleanupTempExportFiles()
        }
    }

    private fun computeMaxImageLongEdge(targetShortEdge: Int): Int {
        return if (targetShortEdge >= 1080) 1920 else 1280
    }

    private fun computeTotalWatchdogTimeoutMs(
        timelineDurationMs: Long,
        shortEdge: Int,
        fps: Int
    ): Long {
        val safeTimelineMs = timelineDurationMs.coerceAtLeast(10_000L)
        val resMultiplier = if (shortEdge >= 1080) 2.6 else 1.8
        val fpsMultiplier = (fps.coerceIn(10, 60).toDouble() / 30.0).coerceIn(0.65, 1.8)
        val computedMs = 90_000L + (safeTimelineMs * resMultiplier * fpsMultiplier).toLong()
        return computedMs.coerceIn(120_000L, 1_500_000L)
    }

    private suspend fun prepareCompressedClipsForExport(
        clips: List<VideoClip>,
        targetShortEdge: Int,
        targetFps: Int,
        targetVideoBitrateBps: Int,
        timelineDurationMs: Long,
        maxLongEdge: Int,
        aspectRatio: AspectRatioPreset,
        cropScaleMode: CropScaleMode,
        preferLosslessPng: Boolean,
        onPrepareProgress: ((Int) -> Unit)? = null
    ): List<VideoClip> = withContext(Dispatchers.IO) {
        val cachedByUri = mutableMapOf<String, PreparedExportImage>()

        clips.map { clip ->
            val key = clip.uri.toString()
            if (!clip.isImage) {
                val isMjpeg = MjpegAviTranscoder.isMjpegVideoClip(context, clip.uri, clip.mimeType)
                if (isMjpeg) {
                    val prepared = cachedByUri.getOrPut(key) {
                        ExportDebugLogger.log(
                            "CLIP_CHECK",
                            "Klip video dikesan sebagai AVI/MJPEG -> menukar ke MP4 sementara..."
                        )
                        val transcodedUri = MjpegAviTranscoder.transcodeToMp4(
                            context = context,
                            sourceUri = clip.uri,
                            targetShortEdge = targetShortEdge,
                            targetFps = targetFps,
                            videoBitrateBps = max(targetVideoBitrateBps * 2, 6_000_000).coerceAtMost(14_000_000),
                            estimatedDurationMs = timelineDurationMs,
                            onProgress = onPrepareProgress
                        ) ?: throw IllegalStateException(
                            "Gagal menukar klip AVI MJPEG ke MP4 sementara. Semak tab Dev Log untuk butiran."
                        )
                        PreparedExportImage(
                            uri = transcodedUri,
                            mimeType = MimeTypes.VIDEO_MP4
                        )
                    }
                    clip.copy(uri = prepared.uri, mimeType = prepared.mimeType)
                } else {
                    ExportDebugLogger.log(
                        "CLIP_CHECK",
                        "Klip video bukan MJPEG (mime=${clip.mimeType}) -> terus ke Transformer"
                    )
                    clip
                }
            } else {
                val prepared = cachedByUri.getOrPut(key) {
                    compressImageToCacheFile(
                        uri = clip.uri,
                        maxLongEdge = maxLongEdge,
                        targetShortEdge = targetShortEdge,
                        aspectRatio = aspectRatio,
                        cropScaleMode = cropScaleMode,
                        preferLosslessPng = preferLosslessPng
                    ) ?: PreparedExportImage(uri = clip.uri, mimeType = clip.mimeType)
                }
                clip.copy(
                    uri = prepared.uri,
                    mimeType = prepared.mimeType
                )
            }
        }
    }

    private fun compressImageToCacheFile(
        uri: Uri,
        maxLongEdge: Int,
        targetShortEdge: Int,
        aspectRatio: AspectRatioPreset,
        cropScaleMode: CropScaleMode,
        preferLosslessPng: Boolean
    ): PreparedExportImage? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            var sampleSize = 1
            while ((rawW / sampleSize) > maxLongEdge * 2 || (rawH / sampleSize) > maxLongEdge * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val curW = decoded.width
            val curH = decoded.height
            val ratioFloat = aspectRatio.aspectRatioFloat

            val needFitBlur = cropScaleMode == CropScaleMode.FIT_BLUR &&
                ratioFloat != null &&
                ratioFloat > 0f &&
                NativeCoreBridge.isNativeLoaded

            val finalBitmap: Bitmap = if (needFitBlur) {
                val safeShort = ((targetShortEdge / 2) * 2).coerceAtLeast(360)
                val canvasW: Int
                val canvasH: Int
                if (ratioFloat!! >= 1f) {
                    canvasH = safeShort
                    canvasW = (((safeShort * ratioFloat).roundToInt() / 2) * 2).coerceAtLeast(360)
                } else {
                    canvasW = safeShort
                    canvasH = (((safeShort / ratioFloat).roundToInt() / 2) * 2).coerceAtLeast(360)
                }

                val srcPixels = IntArray(curW * curH)
                decoded.getPixels(srcPixels, 0, curW, 0, 0, curW, curH)
                decoded.recycle()

                val composedPixels = NativeCoreBridge.composeFitBlurArgbSafe(
                    srcPixels = srcPixels,
                    srcWidth = curW,
                    srcHeight = curH,
                    canvasWidth = canvasW,
                    canvasHeight = canvasH
                )
                if (composedPixels != null && composedPixels.size == canvasW * canvasH) {
                    Bitmap.createBitmap(composedPixels, canvasW, canvasH, Bitmap.Config.ARGB_8888)
                } else {
                    return null
                }
            } else {
                val longest = max(curW, curH)
                val scaleFactor = if (longest > maxLongEdge) {
                    maxLongEdge.toFloat() / longest.toFloat()
                } else {
                    1.0f
                }

                val targetW = (((curW * scaleFactor).roundToInt() / 2) * 2).coerceAtLeast(2)
                val targetH = (((curH * scaleFactor).roundToInt() / 2) * 2).coerceAtLeast(2)

                if (targetW != curW || targetH != curH) {
                    if (NativeCoreBridge.isNativeLoaded) {
                        val srcPixels = IntArray(curW * curH)
                        decoded.getPixels(srcPixels, 0, curW, 0, 0, curW, curH)
                        decoded.recycle()

                        val resizedPixels = NativeCoreBridge.resizeArgbSafe(
                            srcPixels = srcPixels,
                            srcWidth = curW,
                            srcHeight = curH,
                            dstWidth = targetW,
                            dstHeight = targetH
                        )
                        if (resizedPixels != null && resizedPixels.size == targetW * targetH) {
                            Bitmap.createBitmap(resizedPixels, targetW, targetH, Bitmap.Config.ARGB_8888)
                        } else {
                            return null
                        }
                    } else {
                        Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                            if (it != decoded) decoded.recycle()
                        }
                    }
                } else {
                    decoded
                }
            }

            val outFile: File
            val resolvedMime: String
            val formatLabel: String
            if (preferLosslessPng) {
                outFile = File(context.cacheDir, "export_img_${System.nanoTime()}.png")
                FileOutputStream(outFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                resolvedMime = MimeTypes.IMAGE_PNG
                formatLabel = "PNG-Lossless"
            } else {
                outFile = File(context.cacheDir, "export_img_${System.nanoTime()}.jpg")
                FileOutputStream(outFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
                }
                resolvedMime = MimeTypes.IMAGE_JPEG
                formatLabel = "JPEG-94"
            }

            val outW = finalBitmap.width
            val outH = finalBitmap.height
            finalBitmap.recycle()

            val engineTag = if (NativeCoreBridge.isNativeLoaded) "Rust" else "Kotlin"
            ExportDebugLogger.log(
                "COMPRESS[$engineTag]",
                "Gambar: ${rawW}x${rawH} -> ${outW}x${outH} ($formatLabel, mode=${cropScaleMode.name})"
            )

            PreparedExportImage(
                uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                ),
                mimeType = resolvedMime
            )
        } catch (t: Throwable) {
            ExportDebugLogger.logError("COMPRESS", "Gagal memampatkan gambar $uri", t)
            null
        }
    }

    private fun cleanupTempExportFiles() {
        try {
            context.cacheDir.listFiles()?.forEach { file ->
                if ((file.name.startsWith("freeze_frame_") && file.name.endsWith(".png")) ||
                    (file.name.startsWith("export_img_") &&
                        (file.name.endsWith(".jpg") || file.name.endsWith(".png"))) ||
                    (file.name.startsWith("export_mjpeg_") && file.name.endsWith(".mp4")) ||
                    (file.name.startsWith("klipsync_export_") && file.name.endsWith(".mp4"))
                ) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }
}
