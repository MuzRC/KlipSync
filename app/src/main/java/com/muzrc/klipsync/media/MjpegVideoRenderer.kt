package com.muzrc.klipsync.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.SystemClock
import android.view.Surface
import android.view.SurfaceHolder
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.BaseRenderer
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.video.VideoRendererEventListener
import java.nio.ByteBuffer

@OptIn(UnstableApi::class)
class MjpegVideoRenderer(
    eventHandler: Handler?,
    eventListener: VideoRendererEventListener?
) : BaseRenderer(C.TRACK_TYPE_VIDEO) {

    private val eventDispatcher = VideoRendererEventListener.EventDispatcher(eventHandler, eventListener)
    private val inputBuffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)
    private val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val destRect = Rect()

    private var decoderCounters = DecoderCounters()
    private var outputSurface: Surface? = null
    private var inputFormat: Format? = null
    private var decoderNotified = false
    private var hasPendingFrame = false
    private var inputStreamEnded = false
    private var renderedFirstFrame = false
    private var reportedWidth = 0
    private var reportedHeight = 0
    private var lastFrameDrawRealtimeMs = 0L

    private var scratchBuffer = ByteArray(0)
    private var reusableBitmap: Bitmap? = null

    override fun getName(): String = RENDERER_NAME

    override fun supportsFormat(format: Format): Int {
        val mime = format.sampleMimeType ?: return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_TYPE)
        return if (mime.equals(MIME_VIDEO_MJPEG, ignoreCase = true) ||
            mime.equals(MIME_VIDEO_X_MJPEG, ignoreCase = true)
        ) {
            RendererCapabilities.create(C.FORMAT_HANDLED)
        } else {
            RendererCapabilities.create(C.FORMAT_UNSUPPORTED_TYPE)
        }
    }

    override fun handleMessage(messageType: Int, message: Any?) {
        if (messageType == Renderer.MSG_SET_VIDEO_OUTPUT) {
            val newSurface = when (message) {
                is Surface -> message
                is SurfaceHolder -> message.surface
                else -> null
            }
            if (outputSurface !== newSurface) {
                outputSurface = newSurface
                renderedFirstFrame = false
                if (newSurface != null && reportedWidth > 0 && reportedHeight > 0) {
                    eventDispatcher.videoSizeChanged(VideoSize(reportedWidth, reportedHeight))
                }
            }
        } else {
            super.handleMessage(messageType, message)
        }
    }

    override fun onEnabled(joining: Boolean, mayRenderStartOfStream: Boolean) {
        decoderCounters = DecoderCounters()
        eventDispatcher.enabled(decoderCounters)
        decoderNotified = false
        renderedFirstFrame = false
        hasPendingFrame = false
        inputStreamEnded = false
        reportedWidth = 0
        reportedHeight = 0
        lastFrameDrawRealtimeMs = 0L
    }

    override fun onPositionReset(positionUs: Long, joining: Boolean) {
        inputStreamEnded = false
        hasPendingFrame = false
        renderedFirstFrame = false
        lastFrameDrawRealtimeMs = 0L
        inputBuffer.clear()
    }

    override fun onDisabled() {
        inputFormat = null
        hasPendingFrame = false
        inputStreamEnded = false
        renderedFirstFrame = false
        decoderNotified = false
        reportedWidth = 0
        reportedHeight = 0
        inputBuffer.clear()
        recycleBitmap()
        decoderCounters.ensureUpdated()
        eventDispatcher.disabled(decoderCounters)
    }

    override fun onReset() {
        recycleBitmap()
        scratchBuffer = ByteArray(0)
    }

    override fun isReady(): Boolean = renderedFirstFrame || hasPendingFrame || isSourceReady()

    override fun isEnded(): Boolean = inputStreamEnded && !hasPendingFrame

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        if (inputStreamEnded && !hasPendingFrame) return

        if (!hasPendingFrame && !inputStreamEnded) {
            val formatHolder = getFormatHolder()
            inputBuffer.clear()
            when (readSource(formatHolder, inputBuffer, 0)) {
                C.RESULT_FORMAT_READ -> {
                    val fmt = formatHolder.format
                    if (fmt != null) onInputFormatRead(fmt)
                    return
                }
                C.RESULT_BUFFER_READ -> {
                    if (inputBuffer.isEndOfStream) {
                        inputStreamEnded = true
                        return
                    }
                    inputBuffer.flip()
                    hasPendingFrame = true
                }
                C.RESULT_NOTHING_READ -> return
            }
        }

        if (!hasPendingFrame) return

        val surface = outputSurface
        val earlyUs = inputBuffer.timeUs - positionUs
        val isStarted = getState() == Renderer.STATE_STARTED

        if (!renderedFirstFrame) {
            if (surface != null && surface.isValid) {
                decodeAndDrawFrame(surface)
                hasPendingFrame = false
            }
            return
        }

        if (!isStarted) return
        if (earlyUs > MAX_EARLY_US) return

        val nowMs = SystemClock.elapsedRealtime()
        if (earlyUs < -MAX_LATE_DROP_US && (nowMs - lastFrameDrawRealtimeMs) < FORCE_RENDER_INTERVAL_MS) {
            decoderCounters.droppedBufferCount++
            hasPendingFrame = false
            return
        }

        if (surface != null && surface.isValid) {
            decodeAndDrawFrame(surface)
        }
        hasPendingFrame = false
    }

    private fun onInputFormatRead(format: Format) {
        inputFormat = format
        if (!decoderNotified) {
            decoderNotified = true
            eventDispatcher.decoderInitialized(
                DECODER_DISPLAY_NAME,
                SystemClock.elapsedRealtime(),
                0L
            )
        }
        eventDispatcher.inputFormatChanged(format, null)
        if (format.width > 0 && format.height > 0 &&
            (format.width != reportedWidth || format.height != reportedHeight)
        ) {
            reportedWidth = format.width
            reportedHeight = format.height
            eventDispatcher.videoSizeChanged(VideoSize(reportedWidth, reportedHeight))
        }
    }

    private fun decodeAndDrawFrame(surface: Surface) {
        val data = inputBuffer.data ?: return
        val length = data.remaining()
        if (length < 4) return

        val jpegLength = prepareJpegBytesWithDht(data, length)
        if (jpegLength <= 0) return

        val bitmap = decodeReusableBitmap(scratchBuffer, jpegLength) ?: return
        if (bitmap.width > 0 && bitmap.height > 0 &&
            (bitmap.width != reportedWidth || bitmap.height != reportedHeight)
        ) {
            reportedWidth = bitmap.width
            reportedHeight = bitmap.height
            eventDispatcher.videoSizeChanged(VideoSize(reportedWidth, reportedHeight))
        }

        var canvas: Canvas? = null
        try {
            canvas = surface.lockCanvas(null)
            if (canvas != null) {
                destRect.set(0, 0, canvas.width, canvas.height)
                canvas.drawBitmap(bitmap, null, destRect, drawPaint)
            }
        } catch (_: Exception) {
            return
        } finally {
            if (canvas != null) {
                runCatching { surface.unlockCanvasAndPost(canvas) }
            }
        }

        decoderCounters.renderedOutputBufferCount++
        lastFrameDrawRealtimeMs = SystemClock.elapsedRealtime()

        if (!renderedFirstFrame) {
            renderedFirstFrame = true
            eventDispatcher.renderedFirstFrame(surface)
        }
    }

    private fun decodeReusableBitmap(bytes: ByteArray, length: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inMutable = true
            inPreferredConfig = Bitmap.Config.RGB_565
            val candidate = reusableBitmap
            if (candidate != null && !candidate.isRecycled) {
                inBitmap = candidate
            }
        }

        return try {
            BitmapFactory.decodeByteArray(bytes, 0, length, opts)?.also { decoded ->
                if (reusableBitmap !== decoded) {
                    recycleBitmap()
                    reusableBitmap = decoded
                }
            }
        } catch (_: IllegalArgumentException) {
            recycleBitmap()
            val fallbackOpts = BitmapFactory.Options().apply {
                inMutable = true
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, length, fallbackOpts)?.also { decoded ->
                    reusableBitmap = decoded
                }
            }.getOrNull()
        } catch (_: OutOfMemoryError) {
            recycleBitmap()
            null
        }
    }

    private fun prepareJpegBytesWithDht(buffer: ByteBuffer, length: Int): Int {
        val needed = length + STANDARD_MJPEG_DHT.size
        if (scratchBuffer.size < needed) {
            scratchBuffer = ByteArray(needed + 16 * 1024)
        }
        val oldPos = buffer.position()
        buffer.get(scratchBuffer, 0, length)
        buffer.position(oldPos)

        if (length < 4 || scratchBuffer[0] != 0xFF.toByte() || scratchBuffer[1] != 0xD8.toByte()) {
            return length
        }

        var idx = 2
        var hasDht = false
        var sosOffset = -1

        while (idx + 1 < length) {
            if (scratchBuffer[idx] != 0xFF.toByte()) {
                idx++
                continue
            }
            while (idx + 1 < length && scratchBuffer[idx + 1] == 0xFF.toByte()) {
                idx++
            }
            if (idx + 1 >= length) break
            val marker = scratchBuffer[idx + 1].toInt() and 0xFF
            if (marker == 0xC4) {
                hasDht = true
                break
            }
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
            val segLen = ((scratchBuffer[idx + 2].toInt() and 0xFF) shl 8) or
                (scratchBuffer[idx + 3].toInt() and 0xFF)
            if (segLen < 2) break
            idx += 2 + segLen
        }

        if (hasDht || sosOffset <= 0) return length

        val tailLen = length - sosOffset
        System.arraycopy(scratchBuffer, sosOffset, scratchBuffer, sosOffset + STANDARD_MJPEG_DHT.size, tailLen)
        System.arraycopy(STANDARD_MJPEG_DHT, 0, scratchBuffer, sosOffset, STANDARD_MJPEG_DHT.size)
        return length + STANDARD_MJPEG_DHT.size
    }

    private fun recycleBitmap() {
        val bmp = reusableBitmap
        reusableBitmap = null
        if (bmp != null && !bmp.isRecycled) {
            bmp.recycle()
        }
    }

    companion object {
        private const val RENDERER_NAME = "MjpegVideoRenderer"
        const val DECODER_DISPLAY_NAME = "MjpegVideoRenderer (SW)"
        const val MIME_VIDEO_MJPEG = "video/mjpeg"
        const val MIME_VIDEO_X_MJPEG = "video/x-motion-jpeg"

        private const val MAX_EARLY_US = 15_000L
        private const val MAX_LATE_DROP_US = 120_000L
        private const val FORCE_RENDER_INTERVAL_MS = 450L

        internal val STANDARD_MJPEG_DHT = byteArrayOf(
            0xFF.toByte(), 0xC4.toByte(), 0x01, 0xA2.toByte(),
            0x00,
            0x00, 0x01, 0x05, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B,
            0x01,
            0x00, 0x03, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B,
            0x10,
            0x00, 0x02, 0x01, 0x03, 0x03, 0x02, 0x04, 0x03, 0x05, 0x05, 0x04, 0x04, 0x00, 0x00, 0x01, 0x7D,
            0x01, 0x02, 0x03, 0x00, 0x04, 0x11, 0x05, 0x12, 0x21, 0x31, 0x41, 0x06, 0x13, 0x51, 0x61, 0x07,
            0x22, 0x71, 0x14, 0x32, 0x81.toByte(), 0x91.toByte(), 0xA1.toByte(), 0x08,
            0x23, 0x42, 0xB1.toByte(), 0xC1.toByte(), 0x15, 0x52, 0xD1.toByte(), 0xF0.toByte(),
            0x24, 0x33, 0x62, 0x72, 0x82.toByte(), 0x09, 0x0A, 0x16, 0x17, 0x18, 0x19, 0x1A, 0x25, 0x26, 0x27, 0x28,
            0x29, 0x2A, 0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3A, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49,
            0x4A, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5A, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68, 0x69,
            0x6A, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7A, 0x83.toByte(), 0x84.toByte(), 0x85.toByte(),
            0x86.toByte(), 0x87.toByte(), 0x88.toByte(), 0x89.toByte(), 0x8A.toByte(), 0x92.toByte(), 0x93.toByte(),
            0x94.toByte(), 0x95.toByte(), 0x96.toByte(), 0x97.toByte(), 0x98.toByte(), 0x99.toByte(), 0x9A.toByte(),
            0xA2.toByte(), 0xA3.toByte(), 0xA4.toByte(), 0xA5.toByte(), 0xA6.toByte(), 0xA7.toByte(), 0xA8.toByte(),
            0xA9.toByte(), 0xAA.toByte(), 0xB2.toByte(), 0xB3.toByte(), 0xB4.toByte(), 0xB5.toByte(), 0xB6.toByte(),
            0xB7.toByte(), 0xB8.toByte(), 0xB9.toByte(), 0xBA.toByte(), 0xC2.toByte(), 0xC3.toByte(), 0xC4.toByte(),
            0xC5.toByte(), 0xC6.toByte(), 0xC7.toByte(), 0xC8.toByte(), 0xC9.toByte(), 0xCA.toByte(), 0xD2.toByte(),
            0xD3.toByte(), 0xD4.toByte(), 0xD5.toByte(), 0xD6.toByte(), 0xD7.toByte(), 0xD8.toByte(), 0xD9.toByte(),
            0xDA.toByte(), 0xE1.toByte(), 0xE2.toByte(), 0xE3.toByte(), 0xE4.toByte(), 0xE5.toByte(), 0xE6.toByte(),
            0xE7.toByte(), 0xE8.toByte(), 0xE9.toByte(), 0xEA.toByte(), 0xF1.toByte(), 0xF2.toByte(), 0xF3.toByte(),
            0xF4.toByte(), 0xF5.toByte(), 0xF6.toByte(), 0xF7.toByte(), 0xF8.toByte(), 0xF9.toByte(), 0xFA.toByte(),
            0x11,
            0x00, 0x02, 0x01, 0x02, 0x04, 0x04, 0x03, 0x04, 0x07, 0x05, 0x04, 0x04, 0x00, 0x01, 0x02, 0x77,
            0x00, 0x01, 0x02, 0x03, 0x11, 0x04, 0x05, 0x21, 0x31, 0x06, 0x12, 0x41, 0x51, 0x07, 0x61, 0x71,
            0x13, 0x22, 0x32, 0x81.toByte(), 0x08, 0x14, 0x42, 0x91.toByte(), 0xA1.toByte(), 0xB1.toByte(),
            0xC1.toByte(), 0x09, 0x23, 0x33, 0x52, 0xF0.toByte(), 0x15, 0x62, 0x72, 0xD1.toByte(), 0x0A, 0x16,
            0x24, 0x34, 0xE1.toByte(), 0x25, 0xF1.toByte(), 0x17, 0x18, 0x19, 0x1A, 0x26, 0x27, 0x28, 0x29, 0x2A,
            0x35, 0x36, 0x37, 0x38, 0x39, 0x3A, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48, 0x49, 0x4A, 0x53, 0x54,
            0x55, 0x56, 0x57, 0x58, 0x59, 0x5A, 0x63, 0x64, 0x65, 0x66, 0x67, 0x68, 0x69, 0x6A, 0x73, 0x74,
            0x75, 0x76, 0x77, 0x78, 0x79, 0x7A, 0x82.toByte(), 0x83.toByte(), 0x84.toByte(), 0x85.toByte(),
            0x86.toByte(), 0x87.toByte(), 0x88.toByte(), 0x89.toByte(), 0x8A.toByte(), 0x92.toByte(), 0x93.toByte(),
            0x94.toByte(), 0x95.toByte(), 0x96.toByte(), 0x97.toByte(), 0x98.toByte(), 0x99.toByte(), 0x9A.toByte(),
            0xA2.toByte(), 0xA3.toByte(), 0xA4.toByte(), 0xA5.toByte(), 0xA6.toByte(), 0xA7.toByte(), 0xA8.toByte(),
            0xA9.toByte(), 0xAA.toByte(), 0xB2.toByte(), 0xB3.toByte(), 0xB4.toByte(), 0xB5.toByte(), 0xB6.toByte(),
            0xB7.toByte(), 0xB8.toByte(), 0xB9.toByte(), 0xBA.toByte(), 0xC2.toByte(), 0xC3.toByte(), 0xC4.toByte(),
            0xC5.toByte(), 0xC6.toByte(), 0xC7.toByte(), 0xC8.toByte(), 0xC9.toByte(), 0xCA.toByte(), 0xD2.toByte(),
            0xD3.toByte(), 0xD4.toByte(), 0xD5.toByte(), 0xD6.toByte(), 0xD7.toByte(), 0xD8.toByte(), 0xD9.toByte(),
            0xDA.toByte(), 0xE2.toByte(), 0xE3.toByte(), 0xE4.toByte(), 0xE5.toByte(), 0xE6.toByte(), 0xE7.toByte(),
            0xE8.toByte(), 0xE9.toByte(), 0xEA.toByte(), 0xF2.toByte(), 0xF3.toByte(), 0xF4.toByte(), 0xF5.toByte(),
            0xF6.toByte(), 0xF7.toByte(), 0xF8.toByte(), 0xF9.toByte(), 0xFA.toByte()
        )
    }
}
