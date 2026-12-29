package com.muzrc.klipsync.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import com.muzrc.klipsync.util.ExportDebugLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt

object MjpegAviTranscoder {

    private const val TIMEOUT_US = 10_000L

    fun isMjpegVideoClip(context: Context, uri: Uri, mimeType: String?): Boolean {
        if (mimeType?.contains("mjpeg", ignoreCase = true) == true) return true
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.contains("mjpeg", ignoreCase = true) ||
                    mime.contains("motion-jpeg", ignoreCase = true)
                ) {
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

    suspend fun transcodeToMp4(
        context: Context,
        sourceUri: Uri,
        targetShortEdge: Int,
        targetFps: Int,
        videoBitrateBps: Int
    ): Uri? = withContext(Dispatchers.IO) {
        val videoExtractor = MediaExtractor()
        var audioExtractor: MediaExtractor? = null
        var encoder: MediaCodec? = null
        var inputSurface: android.view.Surface? = null
        var muxer: MediaMuxer? = null

        val outFile = File(context.cacheDir, "export_mjpeg_${System.nanoTime()}.mp4")

        try {
            videoExtractor.setDataSource(context, sourceUri, null)
            var videoTrackIdx = -1
            var videoFormat: MediaFormat? = null
            for (i in 0 until videoExtractor.trackCount) {
                val fmt = videoExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    videoTrackIdx = i
                    videoFormat = fmt
                    break
                }
            }
            if (videoTrackIdx < 0 || videoFormat == null) {
                ExportDebugLogger.logError("MJPEG_TRANSCODE", "Tiada trek video ditemui dalam $sourceUri")
                return@withContext null
            }

            val srcW = videoFormat.getInteger(MediaFormat.KEY_WIDTH).coerceAtLeast(2)
            val srcH = videoFormat.getInteger(MediaFormat.KEY_HEIGHT).coerceAtLeast(2)
            val (outW, outH) = computeEvenDimensions(srcW, srcH, targetShortEdge)
            val safeFps = targetFps.coerceIn(10, 30)
            val safeBitrate = videoBitrateBps.coerceIn(400_000, 8_000_000)

            ExportDebugLogger.log(
                "MJPEG_TRANSCODE",
                "Menukar AVI MJPEG ${srcW}x${srcH} -> MP4 H.264 ${outW}x${outH} @ ${safeFps}fps, bitrate=${safeBitrate}bps"
            )

            val encFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, safeBitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    setInteger(
                        MediaFormat.KEY_PROFILE,
                        MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline
                    )
                }
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoMuxTrack = -1
            var muxerStarted = false

            videoExtractor.selectTrack(videoTrackIdx)
            val bufferInfo = MediaCodec.BufferInfo()
            var scratch = ByteArray(256 * 1024)
            var reusableBitmap: Bitmap? = null
            val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG)
            val destRect = Rect(0, 0, outW, outH)
            var frameIndex = 0L

            fun drainEncoder(endOfStream: Boolean) {
                val enc = encoder ?: return
                val mx = muxer ?: return
                if (endOfStream) {
                    enc.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (muxerStarted) {
                            throw IllegalStateException("Format muxer berubah selepas bermula")
                        }
                        videoMuxTrack = mx.addTrack(enc.outputFormat)
                        mx.start()
                        muxerStarted = true
                    } else if (outIdx >= 0) {
                        val outBuf = enc.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && muxerStarted && videoMuxTrack >= 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            mx.writeSampleData(videoMuxTrack, outBuf, bufferInfo)
                        }
                        enc.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            val rawBuffer = ByteBuffer.allocate(1024 * 1024)
            while (true) {
                rawBuffer.clear()
                val sampleSize = videoExtractor.readSampleData(rawBuffer, 0)
                if (sampleSize < 0) break

                val sampleTimeUs = videoExtractor.sampleTime.coerceAtLeast(frameIndex * (1_000_000L / safeFps))
                val jpegLen = copyAndInjectDht(rawBuffer, sampleSize, scratch) { newBuf ->
                    scratch = newBuf
                }
                if (jpegLen > 0) {
                    val opts = BitmapFactory.Options().apply {
                        inMutable = true
                        inPreferredConfig = Bitmap.Config.RGB_565
                        val cand = reusableBitmap
                        if (cand != null && !cand.isRecycled) inBitmap = cand
                    }
                    val bmp = try {
                        BitmapFactory.decodeByteArray(scratch, 0, jpegLen, opts)?.also {
                            if (reusableBitmap !== it) {
                                reusableBitmap?.recycle()
                                reusableBitmap = it
                            }
                        }
                    } catch (_: IllegalArgumentException) {
                        reusableBitmap?.recycle()
                        reusableBitmap = null
                        val fbOpts = BitmapFactory.Options().apply {
                            inMutable = true
                            inPreferredConfig = Bitmap.Config.RGB_565
                        }
                        BitmapFactory.decodeByteArray(scratch, 0, jpegLen, fbOpts)?.also {
                            reusableBitmap = it
                        }
                    }

                    val surf = inputSurface
                    if (bmp != null && surf != null && surf.isValid) {
                        // Lock canvas through Surface control; MediaCodec InputSurface renders via EGL/Canvas
                        val canvas: Canvas? = runCatching { surf.lockCanvas(null) }.getOrNull()
                        if (canvas != null) {
                            canvas.drawColor(Color.BLACK)
                            canvas.drawBitmap(bmp, null, destRect, drawPaint)
                            runCatching { surf.unlockCanvasAndPost(canvas) }
                        }
                        drainEncoder(false)
                        frameIndex++
                    }
                }
                videoExtractor.advance()
            }

            drainEncoder(true)
            reusableBitmap?.recycle()
            reusableBitmap = null

            if (!muxerStarted || videoMuxTrack < 0) {
                ExportDebugLogger.logError("MJPEG_TRANSCODE", "Muxer tidak sempat bermula untuk $sourceUri")
                outFile.delete()
                return@withContext null
            }

            // Salin trek audio (PCM/AAC/dll.) jika serasi dengan MP4 muxer
            val ae = MediaExtractor()
            audioExtractor = ae
            ae.setDataSource(context, sourceUri, null)
            for (i in 0 until ae.trackCount) {
                val fmt = ae.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/") &&
                    (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) ||
                        mime.equals("audio/raw", ignoreCase = true))
                ) {
                    ae.selectTrack(i)
                    val audioMuxTrack = muxer.addTrack(fmt)
                    val aBuf = ByteBuffer.allocate(256 * 1024)
                    val aInfo = MediaCodec.BufferInfo()
                    while (true) {
                        aBuf.clear()
                        val sz = ae.readSampleData(aBuf, 0)
                        if (sz < 0) break
                        aInfo.offset = 0
                        aInfo.size = sz
                        aInfo.presentationTimeUs = ae.sampleTime.coerceAtLeast(0L)
                        aInfo.flags = ae.sampleFlags
                        muxer.writeSampleData(audioMuxTrack, aBuf, aInfo)
                        ae.advance()
                    }
                    break
                }
            }

            muxer.stop()
            muxer.release()
            muxer = null

            ExportDebugLogger.log(
                "MJPEG_TRANSCODE",
                "Selesai penukaran AVI MJPEG -> MP4 ($frameIndex bingkai, ${outFile.length() / 1024} KB)"
            )
            Uri.fromFile(outFile)
        } catch (t: Throwable) {
            ExportDebugLogger.logError("MJPEG_TRANSCODE", "Gagal menukar AVI MJPEG ke MP4", t)
            runCatching { outFile.delete() }
            null
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { inputSurface?.release() }
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor?.release() }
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

    private fun copyAndInjectDht(
        buffer: ByteBuffer,
        length: Int,
        scratch: ByteArray,
        onGrow: (ByteArray) -> Unit
    ): Int {
        val dht = MjpegVideoRenderer.STANDARD_MJPEG_DHT
        var buf = scratch
        if (buf.size < length + dht.size) {
            buf = ByteArray(length + dht.size + 16 * 1024)
            onGrow(buf)
        }
        buffer.get(buf, 0, length)
        if (length < 4 || buf[0] != 0xFF.toByte() || buf[1] != 0xD8.toByte()) {
            return length
        }
        var idx = 2
        var sosOffset = -1
        while (idx + 1 < length) {
            if (buf[idx] != 0xFF.toByte()) {
                idx++
                continue
            }
            while (idx + 1 < length && buf[idx + 1] == 0xFF.toByte()) idx++
            if (idx + 1 >= length) break
            val marker = buf[idx + 1].toInt() and 0xFF
            if (marker == 0xC4) return length
            if (marker == 0xDA) {
                sosOffset = idx
                break
            }
            if (marker == 0xD9) break
            if (marker == 0x01 || marker in 0xD0..0xD8) {
                idx += 2
                continue
            }
            if (idx + 3 >= length) break
            val segLen = ((buf[idx + 2].toInt() and 0xFF) shl 8) or (buf[idx + 3].toInt() and 0xFF)
            if (segLen < 2) break
            idx += 2 + segLen
        }
        if (sosOffset <= 0) return length
        val tailLen = length - sosOffset
        System.arraycopy(buf, sosOffset, buf, sosOffset + dht.size, tailLen)
        System.arraycopy(dht, 0, buf, sosOffset, dht.size)
        return length + dht.size
    }
}
