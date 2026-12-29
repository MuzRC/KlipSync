package com.muzrc.klipsync.media

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

@UnstableApi
object SharpenEffectBuilder {

    /**
     * Membina kesan penajaman GPU (halo-clamped Unsharp Mask) untuk Media3 Transformer.
     * Memulangkan null apabila [sharpness] <= 0.01f supaya tiada beban GPU tambahan.
     */
    fun buildSharpenEffect(sharpness: Float): Effect? {
        val clamped = sharpness.coerceIn(0f, 1f)
        if (clamped <= 0.01f) return null
        return SharpenGlEffect(clamped)
    }

    private class SharpenGlEffect(
        private val sharpness: Float
    ) : GlEffect {

        override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
            val strength = sharpness * 1.8f
            return SharpenGlShaderProgram(useHdr = useHdr, strength = strength)
        }

        override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
            return sharpness <= 0.01f
        }
    }

    private class SharpenGlShaderProgram(
        useHdr: Boolean,
        private val strength: Float
    ) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

        private var width = 1
        private var height = 1
        private var programId = 0
        private var aPosLoc = -1
        private var aTexLoc = -1
        private var uTexSamplerLoc = -1
        private var uTexelSizeLoc = -1
        private var uStrengthLoc = -1

        private val quadVertices: FloatBuffer = ByteBuffer
            .allocateDirect(QUAD_COORDS.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(QUAD_COORDS)
                position(0)
            }

        override fun configure(inputWidth: Int, inputHeight: Int): Size {
            width = inputWidth.coerceAtLeast(1)
            height = inputHeight.coerceAtLeast(1)
            return Size(width, height)
        }

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            try {
                ensureProgramInitialized()

                GLES20.glUseProgram(programId)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, inputTexId)
                GLES20.glUniform1i(uTexSamplerLoc, 0)
                GLES20.glUniform2f(uTexelSizeLoc, 1.0f / width.toFloat(), 1.0f / height.toFloat())
                GLES20.glUniform1f(uStrengthLoc, strength)

                quadVertices.position(0)
                GLES20.glEnableVertexAttribArray(aPosLoc)
                GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 4 * 4, quadVertices)

                quadVertices.position(2)
                GLES20.glEnableVertexAttribArray(aTexLoc)
                GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, 4 * 4, quadVertices)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

                GLES20.glDisableVertexAttribArray(aPosLoc)
                GLES20.glDisableVertexAttribArray(aTexLoc)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
                GLES20.glUseProgram(0)
            } catch (e: VideoFrameProcessingException) {
                throw e
            } catch (e: Exception) {
                throw VideoFrameProcessingException.from(e)
            }
        }

        override fun release() {
            if (programId != 0) {
                GLES20.glDeleteProgram(programId)
                programId = 0
            }
            super.release()
        }

        private fun ensureProgramInitialized() {
            if (programId != 0) return

            val vShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
            val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
            val prog = GLES20.glCreateProgram()
            GLES20.glAttachShader(prog, vShader)
            GLES20.glAttachShader(prog, fShader)
            GLES20.glLinkProgram(prog)
            val status = IntArray(1)
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
            GLES20.glDeleteShader(vShader)
            GLES20.glDeleteShader(fShader)

            if (status[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(prog)
                GLES20.glDeleteProgram(prog)
                throw VideoFrameProcessingException("Gagal memaut shader penajaman GLES20: $log")
            }

            programId = prog
            aPosLoc = GLES20.glGetAttribLocation(programId, "aPos")
            aTexLoc = GLES20.glGetAttribLocation(programId, "aTex")
            uTexSamplerLoc = GLES20.glGetUniformLocation(programId, "uTexSampler")
            uTexelSizeLoc = GLES20.glGetUniformLocation(programId, "uTexelSize")
            uStrengthLoc = GLES20.glGetUniformLocation(programId, "uStrength")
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
                throw VideoFrameProcessingException("Gagal menyusun shader penajaman GLES20: $log")
            }
            return shader
        }

        companion object {
            private val QUAD_COORDS = floatArrayOf(
                -1.0f, -1.0f, 0.0f, 0.0f,
                 1.0f, -1.0f, 1.0f, 0.0f,
                -1.0f,  1.0f, 0.0f, 1.0f,
                 1.0f,  1.0f, 1.0f, 1.0f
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
                uniform sampler2D uTexSampler;
                uniform vec2 uTexelSize;
                uniform float uStrength;

                void main() {
                    vec4 c = texture2D(uTexSampler, vTex);
                    vec3 n = texture2D(uTexSampler, vTex + vec2(0.0, uTexelSize.y)).rgb;
                    vec3 s = texture2D(uTexSampler, vTex - vec2(0.0, uTexelSize.y)).rgb;
                    vec3 e = texture2D(uTexSampler, vTex + vec2(uTexelSize.x, 0.0)).rgb;
                    vec3 w = texture2D(uTexSampler, vTex - vec2(uTexelSize.x, 0.0)).rgb;

                    vec3 blur = (n + s + e + w) * 0.25;
                    vec3 detail = c.rgb - blur;

                    vec3 minN = min(c.rgb, min(min(n, s), min(e, w)));
                    vec3 maxN = max(c.rgb, max(max(n, s), max(e, w)));
                    vec3 sharpened = clamp(c.rgb + detail * uStrength, minN - 0.08, maxN + 0.08);

                    gl_FragColor = vec4(clamp(sharpened, 0.0, 1.0), c.a);
                }
            """
        }
    }
}
