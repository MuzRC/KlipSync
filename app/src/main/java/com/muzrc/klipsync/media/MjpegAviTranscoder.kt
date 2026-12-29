package com.muzrc.klipsync.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import com.muzrc.klipsync.util.ExportDebugLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
object MjpegAviTranscoder {

    private const val EOS_TIMEOUT_US = 10_000L
    private const val INPUT_TIMEOUT_US = 5_000L
    private const val MAX_SAMPLE_BYTES = 16 * 1024 * 1024
    private const val MAX_PENDING_VIDEO_PACKETS_FOR_AUDIO = 45
    private const val EGL_RECORDABLE_ANDROID = 0x3142

    private data class ProbeResult(
        val isMjpeg: Boolean,
        val videoMime: String?,
        val audioMime: String?,
        val width: Int,
        val height: Int,
        val extractorName: String?
    )

    private data class QueuedPacket(
        val data: ByteArray,
        val presentationTimeUs: Long,
        val flags: Int
    )

    fun isMjpegVideoClip(context: Context, uri: Uri, mimeType: String?): Boolean {
        if (isMjpegMime(mimeType)) {
            ExportDebugLogger.log("MJPEG_PROBE", "Kesan MJPEG terus daripada mimeType=$mimeType")
            return true
        }

        val media3Probe = probeWithMedia3(context, uri)
        if (media3Probe != null) {
            ExportDebugLogger.log(
                "MJPEG_PROBE",
                "Media3 probe: extractor=${media3Probe.extractorName}, video=${media3Probe.videoMime} " +
                    "(${media3Probe.width}x${media3Probe.height}), audio=${media3Probe.audioMime}, isMjpeg=${media3Probe.isMjpeg}"
            )
            if (media3Probe.isMjpeg) return true
            if (!media3Probe.videoMime.isNullOrBlank()) return false
        }

        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (isMjpegMime(mime)) {
                    ExportDebugLogger.log("MJPEG_PROBE", "Kesan MJPEG melalui MediaExtractor sistem ($mime)")
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun isMjpegMime(mime: String?): Boolean {
        if (mime.isNullOrBlank()) return false
        return mime.contains("mjpeg", ignoreCase = true) ||
            mime.contains("motion-jpeg", ignoreCase = true)
    }

    private fun hasRiffAviHeader(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val hdr = ByteArray(12)
                var total = 0
                while (total < 12) {
                    val read = stream.read(hdr, total, 12 - total)
                    if (read <= 0) break
                    total += read
                }
                total == 12 &&
                    hdr[0] == 'R'.code.toByte() &&
                    hdr[1] == 'I'.code.toByte() &&
                    hdr[2] == 'F'.code.toByte() &&
                    hdr[3] == 'F'.code.toByte() &&
                    hdr[8] == 'A'.code.toByte() &&
                    hdr[9] == 'V'.code.toByte() &&
                    hdr[10] == 'I'.code.toByte() &&
                    hdr[11] == ' '.code.toByte()
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun selectExtractor(
        context: Context,
        uri: Uri,
        dataSource: DefaultDataSource
    ): Pair<Extractor, DefaultExtractorInput>? {
        val preferAvi = hasRiffAviHeader(context, uri)
        val rawExtractors = DefaultExtractorsFactory().createExtractors(uri, emptyMap())
        val orderedExtractors = if (preferAvi) {
            rawExtractors.sortedByDescending {
                it.javaClass.simpleName.contains("Avi", ignoreCase = true)
            }
        } else {
            rawExtractors.toList()
        }

        val length = dataSource.open(DataSpec(uri))
        val input = DefaultExtractorInput(dataSource, 0L, length)

        for (ext in orderedExtractors) {
            try {
                if (ext.sniff(input)) {
                    input.resetPeekPosition()
                    return ext to input
                }
            } catch (_: EOFException) {
            } catch (_: Exception) {
            } finally {
                runCatching { input.resetPeekPosition() }
            }
        }
        return null
    }

    private fun probeWithMedia3(context: Context, uri: Uri): ProbeResult? {
        val dataSource = DefaultDataSource.Factory(context).createDataSource()
        var selectedExtractor: Extractor? = null
        return try {
            val pair = selectExtractor(context, uri, dataSource) ?: return null
            val extractor = pair.first
            selectedExtractor = extractor
            var input = pair.second

            var videoMime: String? = null
            var audioMime: String? = null
            var width = 0
            var height = 0
            var tracksEnded = false

            val output = object : ExtractorOutput {
                override fun track(id: Int, type: Int): TrackOutput {
                    return object : TrackOutput {
                        override fun format(format: Format) {
                            val mime = format.sampleMimeType
                            if (type == C.TRACK_TYPE_VIDEO || mime?.startsWith("video/") == true) {
                                if (videoMime == null) {
                                    videoMime = mime
                                    width = format.width
                                    height = format.height
                                }
                            } else if (type == C.TRACK_TYPE_AUDIO || mime?.startsWith("audio/") == true) {
                                if (audioMime == null) {
                                    audioMime = mime
                                }
                            }
                        }

                        override fun sampleData(
                            input: DataReader,
                            length: Int,
                            allowEndOfInput: Boolean,
                            sampleDataPart: Int
                        ): Int {
                            val skipBuf = ByteArray(min(length, 4096))
                            val read = input.read(skipBuf, 0, skipBuf.size)
                            if (read == C.RESULT_END_OF_INPUT) {
                                if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                                throw EOFException()
                            }
                            return read
                        }

                        override fun sampleData(
                            data: ParsableByteArray,
                            length: Int,
                            sampleDataPart: Int
                        ) {
                            data.skipBytes(length)
                        }

                        override fun sampleMetadata(
                            timeUs: Long,
                            flags: Int,
                            size: Int,
                            offset: Int,
                            cryptoData: TrackOutput.CryptoData?
                        ) {
                        }
                    }
                }

                override fun endTracks() {
                    tracksEnded = true
                }

                override fun seekMap(seekMap: SeekMap) {
                }
            }

            extractor.init(output)
            val positionHolder = PositionHolder()
            var steps = 0
            var postEndSteps = 0

            while (steps < 256) {
                steps++
                val res = try {
                    extractor.read(input, positionHolder)
                } catch (_: EOFException) {
                    Extractor.RESULT_END_OF_INPUT
                }
                if (tracksEnded && videoMime != null) break
                if (tracksEnded) {
                    postEndSteps++
                    if (postEndSteps >= 24) break
                }
                when (res) {
                    Extractor.RESULT_CONTINUE -> Unit
                    Extractor.RESULT_SEEK -> {
                        runCatching { dataSource.close() }
                        val pos = positionHolder.position
                        val spec = DataSpec.Builder().setUri(uri).setPosition(pos).build()
                        val rem = dataSource.open(spec)
                        val total = if (rem == C.LENGTH_UNSET.toLong()) C.LENGTH_UNSET.toLong() else pos + rem
                        input = DefaultExtractorInput(dataSource, pos, total)
                    }
                    Extractor.RESULT_END_OF_INPUT -> break
                }
            }

            ProbeResult(
                isMjpeg = isMjpegMime(videoMime),
                videoMime = videoMime,
                audioMime = audioMime,
                width = width,
                height = height,
                extractorName = extractor.javaClass.simpleName
            )
        } catch (t: Throwable) {
            ExportDebugLogger.log("MJPEG_PROBE", "Media3 probe gagal: ${t.javaClass.simpleName}: ${t.message}")
            null
        } finally {
            runCatching { selectedExtractor?.release() }
            runCatching { dataSource.close() }
        }
    }

    suspend fun transcodeToMp4(
        context: Context,
        sourceUri: Uri,
        targetShortEdge: Int,
        targetFps: Int,
        videoBitrateBps: Int,
        estimatedDurationMs: Long = 0L,
        onProgress: ((Int) -> Unit)? = null
    ): Uri? = withContext(Dispatchers.IO) {
        val coroutineCtx = currentCoroutineContext()
        val outFile = File(context.cacheDir, "export_mjpeg_${System.nanoTime()}.mp4")
        val dataSource = DefaultDataSource.Factory(context).createDataSource()

        var extractor: Extractor? = null
        var videoEncoder: MediaCodec? = null
        var eglSurfaceHelper: EglCodecInputSurface? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        var reusableBitmap: Bitmap? = null
        var allowInBitmapReuse = true

        try {
            val pair = selectExtractor(context, sourceUri, dataSource)
            if (pair == null) {
                ExportDebugLogger.logError("MJPEG_TRANSCODE", "Tiada Media3 extractor serasi untuk $sourceUri")
                return@withContext null
            }
            extractor = pair.first
            var input = pair.second
            val totalFileBytes = input.length

            val safeFps = targetFps.coerceIn(10, 30)
            val safeBitrate = videoBitrateBps.coerceIn(1_500_000, 14_000_000)
            val defaultFrameStepUs = (1_000_000L / safeFps).coerceAtLeast(16_666L)

            var seekMapDurationUs = if (estimatedDurationMs > 0L) estimatedDurationMs * 1000L else C.TIME_UNSET
            var sourceVideoFormat: Format? = null
            var sourceAudioFormat: Format? = null

            var muxerStarted = false
            var videoMuxTrack = -1
            var audioMuxTrack = -1
            var pendingVideoFormat: MediaFormat? = null
            var pendingAudioFormat: MediaFormat? = null
            val pendingVideoPackets = ArrayDeque<QueuedPacket>()
            val pendingAudioPackets = ArrayDeque<QueuedPacket>()

            var audioMode = AudioMode.NONE
            var audioPcm8Bit = false
            var audioSampleRate = 0
            var audioChannelCount = 0
            var audioBytesPerSampleFrame = 2
            var lastVideoPtsUs = -1L
            var lastAudioPtsUs = -1L
            var encodedVideoFrames = 0L
            var encodedAudioPackets = 0L
            var lastReportedPct = 2
            var lastHeartbeatMs = SystemClock.elapsedRealtime()
            val transcodeStartMs = lastHeartbeatMs

            val videoBufInfo = MediaCodec.BufferInfo()
            val audioBufInfo = MediaCodec.BufferInfo()
            var outW = 0
            var outH = 0

            fun disableAudioAndReleaseEncoder(reason: String) {
                if (audioMode == AudioMode.NONE) return
                ExportDebugLogger.log("MJPEG_TRANSCODE", "Audio dimatikan ($reason); meneruskan video sahaja.")
                audioMode = AudioMode.NONE
                pendingAudioFormat = null
                pendingAudioPackets.clear()
                runCatching { audioEncoder?.stop() }
                runCatching { audioEncoder?.release() }
                audioEncoder = null
            }

            fun tryStartMuxer(forceVideoOnly: Boolean = false) {
                if (muxerStarted) return
                val vFmt = pendingVideoFormat ?: return
                val waitingForAudio = !forceVideoOnly && audioMode != AudioMode.NONE && pendingAudioFormat == null
                if (waitingForAudio) return

                val mx = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxer = mx
                videoMuxTrack = mx.addTrack(vFmt)
                val aFmt = if (!forceVideoOnly) pendingAudioFormat else null
                if (aFmt != null) {
                    audioMuxTrack = try {
                        mx.addTrack(aFmt)
                    } catch (e: Throwable) {
                        disableAudioAndReleaseEncoder("ditolak MediaMuxer: ${e.message}")
                        -1
                    }
                }
                mx.start()
                muxerStarted = true

                val flushInfo = MediaCodec.BufferInfo()
                while (pendingVideoPackets.isNotEmpty()) {
                    val pkt = pendingVideoPackets.removeFirst()
                    flushInfo.set(0, pkt.data.size, pkt.presentationTimeUs, pkt.flags)
                    mx.writeSampleData(videoMuxTrack, ByteBuffer.wrap(pkt.data), flushInfo)
                }
                if (audioMuxTrack >= 0) {
                    while (pendingAudioPackets.isNotEmpty()) {
                        val pkt = pendingAudioPackets.removeFirst()
                        flushInfo.set(0, pkt.data.size, pkt.presentationTimeUs, pkt.flags)
                        mx.writeSampleData(audioMuxTrack, ByteBuffer.wrap(pkt.data), flushInfo)
                    }
                } else {
                    pendingAudioPackets.clear()
                }
            }

            fun writeOrQueueVideoPacket(buf: ByteBuffer, info: MediaCodec.BufferInfo) {
                if (info.size <= 0) return
                if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) return
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                if (muxerStarted && videoMuxTrack >= 0) {
                    muxer?.writeSampleData(videoMuxTrack, buf, info)
                } else {
                    val copy = ByteArray(info.size)
                    buf.get(copy)
                    pendingVideoPackets.addLast(
                        QueuedPacket(copy, info.presentationTimeUs, info.flags)
                    )
                    // Elak menunggu format audio tanpa had jika pengekod AAC tidak bertindak balas
                    if (pendingVideoFormat != null &&
                        audioMode != AudioMode.NONE &&
                        pendingAudioFormat == null &&
                        pendingVideoPackets.size >= MAX_PENDING_VIDEO_PACKETS_FOR_AUDIO
                    ) {
                        disableAudioAndReleaseEncoder("format output AAC lewat melebihi had")
                        tryStartMuxer(forceVideoOnly = true)
                    }
                }
            }

            fun writeOrQueueAudioPacket(buf: ByteBuffer, info: MediaCodec.BufferInfo) {
                if (info.size <= 0) return
                if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) return
                val pts = if (info.presentationTimeUs > lastAudioPtsUs) {
                    info.presentationTimeUs
                } else {
                    lastAudioPtsUs + 1L
                }
                lastAudioPtsUs = pts
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                if (muxerStarted && audioMuxTrack >= 0) {
                    val safeInfo = MediaCodec.BufferInfo().apply {
                        set(info.offset, info.size, pts, info.flags)
                    }
                    muxer?.writeSampleData(audioMuxTrack, buf, safeInfo)
                } else if (audioMode != AudioMode.NONE) {
                    val copy = ByteArray(info.size)
                    buf.get(copy)
                    pendingAudioPackets.addLast(QueuedPacket(copy, pts, info.flags))
                }
                encodedAudioPackets++
            }

            fun drainVideoEncoder(endOfStream: Boolean) {
                val enc = videoEncoder ?: return
                if (endOfStream) {
                    runCatching { enc.signalEndOfInputStream() }
                }
                val timeout = if (endOfStream) EOS_TIMEOUT_US else 0L
                var idleRetries = 0
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(videoBufInfo, timeout)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            idleRetries++
                            if (idleRetries > 100) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            pendingVideoFormat = enc.outputFormat
                            tryStartMuxer(false)
                        }
                        outIdx >= 0 -> {
                            idleRetries = 0
                            val outBuf = enc.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                writeOrQueueVideoPacket(outBuf, videoBufInfo)
                            }
                            enc.releaseOutputBuffer(outIdx, false)
                            if ((videoBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            fun drainAudioEncoder(endOfStream: Boolean) {
                val enc = audioEncoder ?: return
                if (endOfStream) {
                    var queuedEos = false
                    for (attempt in 0 until 25) {
                        val inIdx = enc.dequeueInputBuffer(INPUT_TIMEOUT_US)
                        if (inIdx >= 0) {
                            enc.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                (lastAudioPtsUs.coerceAtLeast(0L) + 1000L),
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            queuedEos = true
                            break
                        }
                        val outIdx = enc.dequeueOutputBuffer(audioBufInfo, 0L)
                        if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            pendingAudioFormat = enc.outputFormat
                            tryStartMuxer(false)
                        } else if (outIdx >= 0) {
                            enc.getOutputBuffer(outIdx)?.let { writeOrQueueAudioPacket(it, audioBufInfo) }
                            enc.releaseOutputBuffer(outIdx, false)
                        }
                    }
                    if (!queuedEos) return
                }

                val timeout = if (endOfStream) EOS_TIMEOUT_US else 0L
                var idleRetries = 0
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(audioBufInfo, timeout)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            idleRetries++
                            if (idleRetries > 60) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            pendingAudioFormat = enc.outputFormat
                            tryStartMuxer(false)
                        }
                        outIdx >= 0 -> {
                            idleRetries = 0
                            val outBuf = enc.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                writeOrQueueAudioPacket(outBuf, audioBufInfo)
                            }
                            enc.releaseOutputBuffer(outIdx, false)
                            if ((audioBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            fun ensureVideoEncoderReady(frameW: Int, frameH: Int) {
                if (videoEncoder != null) return
                val dims = computeEvenDimensions(frameW.coerceAtLeast(2), frameH.coerceAtLeast(2), targetShortEdge)
                outW = dims.first
                outH = dims.second

                ExportDebugLogger.log(
                    "MJPEG_TRANSCODE",
                    "Menukar AVI MJPEG ${frameW}x${frameH} -> MP4 H.264 ${outW}x${outH} @ ${safeFps}fps, " +
                        "bitrate=${safeBitrate}bps, audioMode=$audioMode, saizFail=${if (totalFileBytes > 0) "${totalFileBytes / 1024}KB" else "unknown"}"
                )

                val encFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                    setInteger(
                        MediaFormat.KEY_COLOR_FORMAT,
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, safeBitrate)
                    setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }

                val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                enc.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val surface = enc.createInputSurface()
                enc.start()
                videoEncoder = enc
                eglSurfaceHelper = EglCodecInputSurface(surface, outW, outH).also { it.makeCurrent() }
            }

            fun setupAudioPipeline(fmt: Format) {
                if (audioMode != AudioMode.NONE) return
                val mime = fmt.sampleMimeType.orEmpty()
                val sr = fmt.sampleRate
                val ch = fmt.channelCount

                if (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) && sr > 0 && ch in 1..2) {
                    val aacFmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sr, ch)
                    val csd0 = fmt.initializationData.firstOrNull()
                    if (csd0 != null && csd0.isNotEmpty()) {
                        aacFmt.setByteBuffer("csd-0", ByteBuffer.wrap(csd0))
                        pendingAudioFormat = aacFmt
                        audioMode = AudioMode.PASSTHROUGH_AAC
                        ExportDebugLogger.log("MJPEG_TRANSCODE", "Trek audio AAC ($sr Hz, ${ch}ch) disalin terus.")
                        return
                    }
                }

                val isPcm = mime.equals(MimeTypes.AUDIO_RAW, ignoreCase = true) ||
                    mime.equals("audio/raw", ignoreCase = true)
                val supportedPcmDepth = fmt.pcmEncoding == C.ENCODING_PCM_16BIT ||
                    fmt.pcmEncoding == C.ENCODING_PCM_8BIT

                if (isPcm && supportedPcmDepth && sr in 8000..48000 && ch in 1..2) {
                    try {
                        val aacBitrate = when {
                            sr <= 11025 -> if (ch == 1) 24_000 else 48_000
                            sr <= 22050 -> if (ch == 1) 32_000 else 64_000
                            else -> if (ch == 1) 64_000 else 128_000
                        }
                        val aacFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sr, ch).apply {
                            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                            setInteger(MediaFormat.KEY_BIT_RATE, aacBitrate)
                            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
                        }
                        val aEnc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                        aEnc.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                        aEnc.start()
                        audioEncoder = aEnc
                        audioPcm8Bit = (fmt.pcmEncoding == C.ENCODING_PCM_8BIT)
                        audioSampleRate = sr
                        audioChannelCount = ch
                        audioBytesPerSampleFrame = (if (audioPcm8Bit) 1 else 2) * ch
                        audioMode = AudioMode.ENCODE_PCM_TO_AAC
                        ExportDebugLogger.log(
                            "MJPEG_TRANSCODE",
                            "Trek audio PCM (${if (audioPcm8Bit) "8-bit" else "16-bit"}, $sr Hz, ${ch}ch) -> AAC ${aacBitrate / 1000}kbps."
                        )
                    } catch (e: Throwable) {
                        ExportDebugLogger.log(
                            "MJPEG_TRANSCODE",
                            "Pengekod AAC gagal dimulakan (${e.message}); meneruskan video sahaja."
                        )
                        runCatching { audioEncoder?.release() }
                        audioEncoder = null
                        audioMode = AudioMode.NONE
                    }
                } else {
                    ExportDebugLogger.log(
                        "MJPEG_TRANSCODE",
                        "Trek audio ($mime, sr=$sr, ch=$ch, pcmEnc=${fmt.pcmEncoding}) tidak disokong MP4; meneruskan video sahaja."
                    )
                }
            }

            fun decodeJpegToBitmap(buf: ByteArray, jpegLen: Int): Bitmap? {
                if (allowInBitmapReuse) {
                    val candidate = reusableBitmap
                    if (candidate != null && !candidate.isRecycled && candidate.isMutable) {
                        val reuseOpts = BitmapFactory.Options().apply {
                            inMutable = true
                            inSampleSize = 1
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                            inBitmap = candidate
                        }
                        val reused = try {
                            BitmapFactory.decodeByteArray(buf, 0, jpegLen, reuseOpts)
                        } catch (_: IllegalArgumentException) {
                            null
                        } catch (_: OutOfMemoryError) {
                            null
                        }
                        if (reused != null) {
                            if (reusableBitmap !== reused) {
                                val old = reusableBitmap
                                reusableBitmap = reused
                                if (old != null && !old.isRecycled) old.recycle()
                            }
                            return reused
                        }
                        allowInBitmapReuse = false
                    }
                }

                val freshOpts = BitmapFactory.Options().apply {
                    inMutable = true
                    inSampleSize = 1
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                return try {
                    val decoded = BitmapFactory.decodeByteArray(buf, 0, jpegLen, freshOpts)
                    if (decoded != null) {
                        val old = reusableBitmap
                        reusableBitmap = decoded
                        if (old != null && old !== decoded && !old.isRecycled) {
                            old.recycle()
                        }
                    }
                    decoded
                } catch (_: OutOfMemoryError) {
                    reusableBitmap?.recycle()
                    reusableBitmap = null
                    null
                }
            }

            fun feedPcmToAudioEncoder(rawBytes: ByteArray, startOffset: Int, length: Int, basePtsUs: Long) {
                val aEnc = audioEncoder ?: return
                if (length <= 0 || audioSampleRate <= 0 || audioBytesPerSampleFrame <= 0) return

                val pcm16Bytes: ByteArray
                val pcm16Offset: Int
                val pcm16Len: Int
                if (audioPcm8Bit) {
                    val out = ByteArray(length * 2)
                    var j = 0
                    for (i in 0 until length) {
                        val sample16 = ((rawBytes[startOffset + i].toInt() and 0xFF) - 128) shl 8
                        out[j++] = (sample16 and 0xFF).toByte()
                        out[j++] = ((sample16 ushr 8) and 0xFF).toByte()
                    }
                    pcm16Bytes = out
                    pcm16Offset = 0
                    pcm16Len = out.size
                } else {
                    pcm16Bytes = rawBytes
                    pcm16Offset = startOffset
                    pcm16Len = length
                }

                val bytesPer16BitFrame = (2 * audioChannelCount).coerceAtLeast(2)
                var pos = 0
                var noInputRetries = 0
                while (pos < pcm16Len && coroutineCtx.isActive) {
                    drainAudioEncoder(false)
                    val inIdx = aEnc.dequeueInputBuffer(INPUT_TIMEOUT_US)
                    if (inIdx < 0) {
                        noInputRetries++
                        if (noInputRetries >= 30) {
                            disableAudioAndReleaseEncoder("pengekod AAC tidak menerima buffer input")
                            tryStartMuxer(forceVideoOnly = true)
                            return
                        }
                        continue
                    }
                    noInputRetries = 0
                    val inBuf = aEnc.getInputBuffer(inIdx) ?: continue
                    inBuf.clear()
                    val chunkSize = min(inBuf.remaining(), pcm16Len - pos)
                    val alignedChunk = (chunkSize / bytesPer16BitFrame) * bytesPer16BitFrame
                    val toWrite = if (alignedChunk > 0) alignedChunk else chunkSize
                    inBuf.put(pcm16Bytes, pcm16Offset + pos, toWrite)
                    val framesBefore = pos / bytesPer16BitFrame
                    val chunkPtsUs = basePtsUs + (framesBefore * 1_000_000L / audioSampleRate)
                    aEnc.queueInputBuffer(inIdx, 0, toWrite, chunkPtsUs, 0)
                    pos += toWrite
                }
                drainAudioEncoder(false)
            }

            fun reportProgressAndHeartbeat(currentInputPos: Long, currentPtsUs: Long) {
                val pct = when {
                    totalFileBytes > 0L -> {
                        (2 + ((currentInputPos.coerceAtLeast(0L) * 45L) / totalFileBytes).toInt()).coerceIn(2, 47)
                    }
                    seekMapDurationUs > 0L -> {
                        (2 + ((currentPtsUs.coerceAtLeast(0L) * 45L) / seekMapDurationUs).toInt()).coerceIn(2, 47)
                    }
                    else -> {
                        (lastReportedPct + 1).coerceAtMost(46)
                    }
                }
                if (pct > lastReportedPct) {
                    lastReportedPct = pct
                    onProgress?.invoke(pct)
                }

                val nowMs = SystemClock.elapsedRealtime()
                if (nowMs - lastHeartbeatMs >= 3_000L) {
                    lastHeartbeatMs = nowMs
                    val elapsedSec = (nowMs - transcodeStartMs) / 1000L
                    ExportDebugLogger.log(
                        "MJPEG_TRANSCODE",
                        "Kemajuan ${lastReportedPct}% (${elapsedSec}s): video=$encodedVideoFrames bingkai, " +
                            "audio=$encodedAudioPackets paket, muxer=$muxerStarted"
                    )
                }
            }

            var sampleActivityCounter = 0L

            val videoTrackOutput = object : SampleAccumulatorTrackOutput() {
                override fun onFormat(format: Format) {
                    if (sourceVideoFormat == null) {
                        sourceVideoFormat = format
                    }
                }

                override fun onSampleReady(
                    buffer: ByteArray,
                    startOffset: Int,
                    size: Int,
                    timeUs: Long,
                    flags: Int
                ) {
                    sampleActivityCounter++
                    if (size < 4) return
                    if (startOffset > 0) {
                        System.arraycopy(buffer, startOffset, buffer, 0, size)
                    }
                    val needed = size + MjpegVideoRenderer.STANDARD_MJPEG_DHT.size
                    val workBuf = ensureCapacityForDht(needed)
                    val jpegLen = MjpegVideoRenderer.injectDhtInPlace(workBuf, size)
                    if (jpegLen < 4) return

                    val bmp = decodeJpegToBitmap(workBuf, jpegLen) ?: return
                    val initW = sourceVideoFormat?.width?.takeIf { it > 0 } ?: bmp.width
                    val initH = sourceVideoFormat?.height?.takeIf { it > 0 } ?: bmp.height
                    ensureVideoEncoderReady(initW, initH)

                    val ptsUs = when {
                        timeUs != C.TIME_UNSET && timeUs > lastVideoPtsUs -> timeUs
                        lastVideoPtsUs < 0L -> 0L
                        else -> lastVideoPtsUs + defaultFrameStepUs
                    }
                    lastVideoPtsUs = ptsUs

                    eglSurfaceHelper?.drawBitmapAndSwap(bmp, ptsUs * 1000L)
                    drainVideoEncoder(false)
                    encodedVideoFrames++

                    if (encodedVideoFrames % 8L == 0L) {
                        reportProgressAndHeartbeat(input.position, ptsUs)
                    }
                }
            }

            val audioTrackOutput = object : SampleAccumulatorTrackOutput() {
                override fun onFormat(format: Format) {
                    if (sourceAudioFormat == null) {
                        sourceAudioFormat = format
                        setupAudioPipeline(format)
                    }
                }

                override fun onSampleReady(
                    buffer: ByteArray,
                    startOffset: Int,
                    size: Int,
                    timeUs: Long,
                    flags: Int
                ) {
                    sampleActivityCounter++
                    if (size <= 0 || audioMode == AudioMode.NONE) return
                    val safePts = if (timeUs != C.TIME_UNSET && timeUs >= 0L) timeUs else lastAudioPtsUs.coerceAtLeast(0L)
                    when (audioMode) {
                        AudioMode.PASSTHROUGH_AAC -> {
                            val info = MediaCodec.BufferInfo().apply {
                                set(startOffset, size, safePts, 0)
                            }
                            writeOrQueueAudioPacket(ByteBuffer.wrap(buffer), info)
                        }
                        AudioMode.ENCODE_PCM_TO_AAC -> {
                            feedPcmToAudioEncoder(buffer, startOffset, size, safePts)
                        }
                        AudioMode.NONE -> Unit
                    }
                }
            }

            val dummyTrackOutput = object : TrackOutput {
                override fun format(format: Format) = Unit
                override fun sampleData(
                    input: DataReader,
                    length: Int,
                    allowEndOfInput: Boolean,
                    sampleDataPart: Int
                ): Int {
                    val tmp = ByteArray(min(length, 4096))
                    val r = input.read(tmp, 0, tmp.size)
                    if (r == C.RESULT_END_OF_INPUT) {
                        if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                        throw EOFException()
                    }
                    return r
                }

                override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
                    data.skipBytes(length)
                }

                override fun sampleMetadata(
                    timeUs: Long,
                    flags: Int,
                    size: Int,
                    offset: Int,
                    cryptoData: TrackOutput.CryptoData?
                ) = Unit
            }

            var assignedVideoTrack = false
            var assignedAudioTrack = false

            val extractorOutput = object : ExtractorOutput {
                override fun track(id: Int, type: Int): TrackOutput {
                    return when {
                        type == C.TRACK_TYPE_VIDEO && !assignedVideoTrack -> {
                            assignedVideoTrack = true
                            videoTrackOutput
                        }
                        type == C.TRACK_TYPE_AUDIO && !assignedAudioTrack -> {
                            assignedAudioTrack = true
                            audioTrackOutput
                        }
                        else -> dummyTrackOutput
                    }
                }

                override fun endTracks() = Unit

                override fun seekMap(seekMap: SeekMap) {
                    val dur = seekMap.durationUs
                    if (dur != C.TIME_UNSET && dur > 0L) {
                        seekMapDurationUs = dur
                    }
                }
            }

            extractor.init(extractorOutput)
            val positionHolder = PositionHolder()
            var stagnantReads = 0

            while (coroutineCtx.isActive) {
                val posBefore = input.position
                val actBefore = sampleActivityCounter
                val res = try {
                    extractor.read(input, positionHolder)
                } catch (_: EOFException) {
                    Extractor.RESULT_END_OF_INPUT
                }
                when (res) {
                    Extractor.RESULT_CONTINUE -> {
                        if (input.position == posBefore && sampleActivityCounter == actBefore) {
                            stagnantReads++
                            if (stagnantReads > 500) {
                                ExportDebugLogger.log(
                                    "MJPEG_TRANSCODE",
                                    "Pembaca AVI berhenti pada kedudukan $posBefore (tiada data baharu)."
                                )
                                break
                            }
                        } else {
                            stagnantReads = 0
                        }
                    }
                    Extractor.RESULT_SEEK -> {
                        stagnantReads = 0
                        runCatching { dataSource.close() }
                        val pos = positionHolder.position
                        val spec = DataSpec.Builder().setUri(sourceUri).setPosition(pos).build()
                        val rem = dataSource.open(spec)
                        val total = if (rem == C.LENGTH_UNSET.toLong()) C.LENGTH_UNSET.toLong() else pos + rem
                        input = DefaultExtractorInput(dataSource, pos, total)
                    }
                    Extractor.RESULT_END_OF_INPUT -> break
                }
            }

            if (!coroutineCtx.isActive) {
                ExportDebugLogger.log("MJPEG_TRANSCODE", "Penukaran AVI MJPEG dibatalkan oleh pengguna.")
                runCatching { outFile.delete() }
                return@withContext null
            }

            drainVideoEncoder(true)
            if (audioMode == AudioMode.ENCODE_PCM_TO_AAC) {
                drainAudioEncoder(true)
            }

            if (!muxerStarted) {
                tryStartMuxer(forceVideoOnly = true)
            }

            if (!muxerStarted || videoMuxTrack < 0 || encodedVideoFrames == 0L) {
                ExportDebugLogger.logError(
                    "MJPEG_TRANSCODE",
                    "Gagal menghasilkan fail MP4 (muxerStarted=$muxerStarted, frames=$encodedVideoFrames)"
                )
                runCatching { outFile.delete() }
                return@withContext null
            }

            muxer?.stop()
            muxer?.release()
            muxer = null

            val elapsedSec = (SystemClock.elapsedRealtime() - transcodeStartMs) / 1000.0
            ExportDebugLogger.log(
                "MJPEG_TRANSCODE",
                "Selesai AVI MJPEG -> MP4 dalam ${String.format(java.util.Locale.US, "%.1f", elapsedSec)}s " +
                    "(${outW}x${outH}, $encodedVideoFrames bingkai video, $encodedAudioPackets paket audio, ${outFile.length() / 1024} KB)"
            )
            onProgress?.invoke(48)
            Uri.fromFile(outFile)
        } catch (t: Throwable) {
            ExportDebugLogger.logError("MJPEG_TRANSCODE", "Gagal menukar AVI MJPEG ke MP4", t)
            runCatching { outFile.delete() }
            null
        } finally {
            runCatching { reusableBitmap?.recycle() }
            reusableBitmap = null
            runCatching { eglSurfaceHelper?.release() }
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
            runCatching { dataSource.close() }
        }
    }

    private enum class AudioMode {
        NONE,
        PASSTHROUGH_AAC,
        ENCODE_PCM_TO_AAC
    }

    private abstract class SampleAccumulatorTrackOutput : TrackOutput {
        private var sampleBuf = ByteArray(256 * 1024)
        private var bufferedSize = 0

        abstract fun onFormat(format: Format)

        abstract fun onSampleReady(
            buffer: ByteArray,
            startOffset: Int,
            size: Int,
            timeUs: Long,
            flags: Int
        )

        protected fun ensureCapacityForDht(neededSize: Int): ByteArray {
            if (sampleBuf.size < neededSize) {
                val nextCap = maxOf(neededSize + 16 * 1024, sampleBuf.size * 2)
                sampleBuf = sampleBuf.copyOf(nextCap)
            }
            return sampleBuf
        }

        override fun format(format: Format) {
            onFormat(format)
        }

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int
        ): Int {
            if (length <= 0) return 0
            if (bufferedSize + length > MAX_SAMPLE_BYTES) {
                val skipBuf = ByteArray(min(length, 4096))
                val r = input.read(skipBuf, 0, skipBuf.size)
                if (r == C.RESULT_END_OF_INPUT) {
                    if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                    throw EOFException()
                }
                return r
            }
            ensureBufferSize(bufferedSize + length)
            val bytesRead = input.read(sampleBuf, bufferedSize, length)
            if (bytesRead == C.RESULT_END_OF_INPUT) {
                if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                throw EOFException()
            }
            bufferedSize += bytesRead
            return bytesRead
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            if (length <= 0) return
            if (bufferedSize + length > MAX_SAMPLE_BYTES) {
                data.skipBytes(length)
                return
            }
            ensureBufferSize(bufferedSize + length)
            data.readBytes(sampleBuf, bufferedSize, length)
            bufferedSize += length
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?
        ) {
            val total = bufferedSize
            bufferedSize = 0
            if (size <= 0 || size > total) return
            val start = (total - offset - size).coerceAtLeast(0)
            if (start + size > total) return
            onSampleReady(sampleBuf, start, size, timeUs, flags)
        }

        private fun ensureBufferSize(needed: Int) {
            if (sampleBuf.size < needed) {
                val newCap = maxOf(needed + 32 * 1024, sampleBuf.size * 2)
                sampleBuf = sampleBuf.copyOf(newCap)
            }
        }
    }

    private class EglCodecInputSurface(
        private val surface: Surface,
        private val viewportW: Int,
        private val viewportH: Int
    ) {
        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        private var programId = 0
        private var textureId = 0
        private var posHandle = -1
        private var texHandle = -1
        private var samplerHandle = -1

        private var uploadedWidth = -1
        private var uploadedHeight = -1
        private var uploadedConfig: Bitmap.Config? = null

        private val quadVertices: FloatBuffer = ByteBuffer
            .allocateDirect(QUAD_COORDS.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(QUAD_COORDS)
                position(0)
            }

        init {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                throw IllegalStateException("Gagal mendapatkan EGL14 default display")
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                throw IllegalStateException("Gagal memulakan EGL14")
            }

            val config = chooseConfig(withRecordable = true)
                ?: chooseConfig(withRecordable = false)
                ?: throw IllegalStateException("Tiada konfigurasi EGL14 ES2 yang serasi")

            val ctxAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            )
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                throw IllegalStateException("Gagal mencipta EGLContext")
            }

            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, surfaceAttribs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                throw IllegalStateException("Gagal mencipta EGLSurface untuk pengekod")
            }
        }

        private fun chooseConfig(withRecordable: Boolean): EGLConfig? {
            val attribs = if (withRecordable) {
                intArrayOf(
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL_RECORDABLE_ANDROID, 1,
                    EGL14.EGL_NONE
                )
            } else {
                intArrayOf(
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_NONE
                )
            }
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            val ok = EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0)
            return if (ok && numConfigs[0] > 0) configs[0] else null
        }

        fun makeCurrent() {
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                throw IllegalStateException("eglMakeCurrent gagal")
            }
            initGlObjects()
        }

        private fun initGlObjects() {
            val vShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
            val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
            programId = GLES20.glCreateProgram()
            GLES20.glAttachShader(programId, vShader)
            GLES20.glAttachShader(programId, fShader)
            GLES20.glLinkProgram(programId)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, linkStatus, 0)
            GLES20.glDeleteShader(vShader)
            GLES20.glDeleteShader(fShader)
            if (linkStatus[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(programId)
                GLES20.glDeleteProgram(programId)
                programId = 0
                throw IllegalStateException("Gagal memaut program GLES20: $log")
            }

            posHandle = GLES20.glGetAttribLocation(programId, "aPos")
            texHandle = GLES20.glGetAttribLocation(programId, "aTex")
            samplerHandle = GLES20.glGetUniformLocation(programId, "uTex")

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            textureId = textures[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun compileShader(type: Int, src: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                throw IllegalStateException("Gagal menyusun shader GLES20: $log")
            }
            return shader
        }

        fun drawBitmapAndSwap(bitmap: Bitmap, presentationTimeNs: Long) {
            GLES20.glViewport(0, 0, viewportW, viewportH)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUseProgram(programId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1i(samplerHandle, 0)

            val cfg = bitmap.config ?: Bitmap.Config.ARGB_8888
            if (bitmap.width != uploadedWidth || bitmap.height != uploadedHeight || cfg != uploadedConfig) {
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
                uploadedWidth = bitmap.width
                uploadedHeight = bitmap.height
                uploadedConfig = cfg
            } else {
                GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
            }

            quadVertices.position(0)
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 4 * 4, quadVertices)

            quadVertices.position(2)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 4 * 4, quadVertices)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDisableVertexAttribArray(texHandle)

            EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeNs)
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)
        }

        fun release() {
            if (textureId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
                textureId = 0
            }
            if (programId != 0) {
                GLES20.glDeleteProgram(programId)
                programId = 0
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            eglSurface = EGL14.EGL_NO_SURFACE
            surface.release()
        }

        companion object {
            private val QUAD_COORDS = floatArrayOf(
                -1.0f, -1.0f, 0.0f, 1.0f,
                 1.0f, -1.0f, 1.0f, 1.0f,
                -1.0f,  1.0f, 0.0f, 0.0f,
                 1.0f,  1.0f, 1.0f, 0.0f
            )

            private const val VERTEX_SHADER = """
                attribute vec2 aPos;
                attribute vec2 aTex;
                varying vec2 vTex;
                void main() {
                    gl_Position = vec4(aPos, 0.0, 1.0);
                    vTex = aTex;
                }
            """

            private const val FRAGMENT_SHADER = """
                precision mediump float;
                varying vec2 vTex;
                uniform sampler2D uTex;
                void main() {
                    gl_FragColor = texture2D(uTex, vTex);
                }
            """
        }
    }

    private fun computeEvenDimensions(srcW: Int, srcH: Int, targetShortEdge: Int): Pair<Int, Int> {
        val shortSide = min(srcW, srcH)
        val scale = if (shortSide > targetShortEdge) {
            targetShortEdge.toFloat() / shortSide.toFloat()
        } else {
            1.0f
        }
        val w = (((srcW * scale).roundToInt() / 2) * 2).coerceAtLeast(2)
        val h = (((srcH * scale).roundToInt() / 2) * 2).coerceAtLeast(2)
        return w to h
    }
}
