package io.droidnux.app.platform.hardware

import android.opengl.EGL14
import android.opengl.GLES20
import io.droidnux.core.hardware.GraphicsFrameProbe
import io.droidnux.core.hardware.GraphicsFrameSample
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * E28: a real GPU *graphics* workload for the extended benchmark's long-stubbed
 * `gpu_graphics_frame_time` row.
 *
 * The old row reported NOT_TESTED because no frame workload existed — compute results were never
 * allowed to stand in for graphics. This probe creates an offscreen EGL pbuffer context on its own
 * thread, rasterises a fullscreen triangle with an animated fragment shader for [FRAMES] frames
 * (timing draw + `glFinish` per frame), and proves the GPU did the work by reading back pixels
 * whose checksum must change as the animation time advances. Only then does the suite report
 * VERIFIED with a frame-time/FPS number; every GL failure path returns `verified=false` with the
 * reason instead of a fabricated FPS.
 */
class AndroidGlesGraphicsBenchmark {

    fun asFrameProbe(): GraphicsFrameProbe = GraphicsFrameProbe { cancelled -> run(cancelled) }

    fun run(cancelled: AtomicBoolean): GraphicsFrameSample? {
        var result: GraphicsFrameSample? = null
        var failure: Throwable? = null
        val thread = Thread({
            try {
                result = runOnGlThread(cancelled)
            } catch (t: Throwable) {
                failure = t
            }
        }, "droidnux-gles-graphics-probe")
        thread.start()
        thread.join()
        failure?.let { throw it }
        return result
    }

    private fun runOnGlThread(cancelled: AtomicBoolean): GraphicsFrameSample? {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return failed("no EGL display")
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
            return failed("eglInitialize failed (error=0x${EGL14.eglGetError().toString(16)})")
        }
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        try {
            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                return failed("eglChooseConfig found no RGBA8/GLES2 config")
            }
            val config = configs[0] ?: return failed("eglChooseConfig returned no config")
            context = EGL14.eglCreateContext(
                display,
                config,
                EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
                0,
            )
            if (context == EGL14.EGL_NO_CONTEXT) {
                return failed("eglCreateContext failed (error=0x${EGL14.eglGetError().toString(16)})")
            }
            surface = EGL14.eglCreatePbufferSurface(
                display,
                config,
                intArrayOf(EGL14.EGL_WIDTH, WIDTH, EGL14.EGL_HEIGHT, HEIGHT, EGL14.EGL_NONE),
                0,
            )
            if (surface == EGL14.EGL_NO_SURFACE) {
                return failed("eglCreatePbufferSurface failed (error=0x${EGL14.eglGetError().toString(16)})")
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                return failed("eglMakeCurrent failed (error=0x${EGL14.eglGetError().toString(16)})")
            }

            val renderer = GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
            val vendor = GLES20.glGetString(GLES20.GL_VENDOR).orEmpty()
            val versionString = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
            val rendererLabel = listOf(vendor, renderer).filter { it.isNotBlank() }
                .joinToString(" ").trim().ifBlank { "OpenGL ES" }

            val program = buildProgram() ?: return failed("shader compile/link failed")
            val posHandle = GLES20.glGetAttribLocation(program, "aPos")
            val timeHandle = GLES20.glGetUniformLocation(program, "uTime")
            val resHandle = GLES20.glGetUniformLocation(program, "uRes")
            if (posHandle < 0 || timeHandle < 0 || resHandle < 0) {
                return failed("program interface missing (aPos/uTime/uRes)")
            }
            val vertices: FloatBuffer = ByteBuffer.allocateDirect(FRAME_VERTICES.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                    put(FRAME_VERTICES)
                    position(0)
                }

            GLES20.glViewport(0, 0, WIDTH, HEIGHT)
            GLES20.glUseProgram(program)
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertices)
            GLES20.glUniform2f(resHandle, WIDTH.toFloat(), HEIGHT.toFloat())

            val frameTimesMs = ArrayList<Double>(FRAMES)
            val pixels = ByteArray(READBACK_SIZE * READBACK_SIZE * 4)
            var checksum = 0L
            var firstChecksum: Long? = null
            var lastChecksum: Long? = null
            var alphaOk = true
            var framesDone = 0
            for (frame in 0 until FRAMES) {
                if (cancelled.get()) break
                val startNs = System.nanoTime()
                GLES20.glUniform1f(timeHandle, frame / FRAMES.toFloat() * 6.28318f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
                GLES20.glFinish()
                val elapsedMs = (System.nanoTime() - startNs).coerceAtLeast(1L) / 1_000_000.0
                frameTimesMs += elapsedMs
                framesDone++
                if (frame % 30 == 0 || frame == FRAMES - 1) {
                    GLES20.glReadPixels(
                        WIDTH / 2 - READBACK_SIZE / 2,
                        HEIGHT / 2 - READBACK_SIZE / 2,
                        READBACK_SIZE,
                        READBACK_SIZE,
                        GLES20.GL_RGBA,
                        GLES20.GL_UNSIGNED_BYTE,
                        ByteBuffer.wrap(pixels),
                    )
                    var sum = 0L
                    var i = 0
                    while (i < pixels.size) {
                        val v = pixels[i].toInt() and 0xFF
                        sum += v.toLong() * (i + 1)
                        if (i % 4 == 3 && v != 255) alphaOk = false
                        i++
                    }
                    checksum += sum
                    if (firstChecksum == null) firstChecksum = sum
                    lastChecksum = sum
                }
            }
            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDeleteProgram(program)

            val glError = GLES20.glGetError()
            val animated = firstChecksum != null && lastChecksum != null && firstChecksum != lastChecksum
            val verified = framesDone == FRAMES && glError == GLES20.GL_NO_ERROR && animated && alphaOk
            val error = when {
                cancelled.get() -> "cancelled"
                framesDone != FRAMES -> "only $framesDone of $FRAMES frames rendered"
                glError != GLES20.GL_NO_ERROR -> "GL error 0x${glError.toString(16)} after the loop"
                !animated -> "readback did not change between first and last sampled frame (static image)"
                !alphaOk -> "readback alpha channel was not opaque"
                else -> null
            }
            return GraphicsFrameSample(
                renderer = rendererLabel + if (versionString.isNotBlank()) " • $versionString" else "",
                width = WIDTH,
                height = HEIGHT,
                frameTimesMs = frameTimesMs,
                checksum = checksum,
                verified = verified,
                error = error,
            )
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                runCatching { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT) }
                if (surface != EGL14.EGL_NO_SURFACE) runCatching { EGL14.eglDestroySurface(display, surface) }
                if (context != EGL14.EGL_NO_CONTEXT) runCatching { EGL14.eglDestroyContext(display, context) }
                runCatching { EGL14.eglTerminate(display) }
            }
        }
    }

    private fun failed(reason: String): GraphicsFrameSample = GraphicsFrameSample(
        renderer = "OpenGL ES",
        width = WIDTH,
        height = HEIGHT,
        frameTimesMs = emptyList(),
        checksum = 0L,
        verified = false,
        error = reason,
    )

    private fun buildProgram(): Int? {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER) ?: return null
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER) ?: return null
        val program = GLES20.glCreateProgram()
        if (program == 0) return null
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        if (linked[0] != GLES20.GL_TRUE) {
            GLES20.glDeleteProgram(program)
            return null
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int? {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) return null
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] != GLES20.GL_TRUE) {
            GLES20.glDeleteShader(shader)
            return null
        }
        return shader
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 360
        const val FRAMES = 120
        const val READBACK_SIZE = 16

        /** One big triangle covering the viewport (and beyond) — a pure fragment-cost workload. */
        val FRAME_VERTICES = floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)

        const val VERTEX_SHADER = """
            attribute vec2 aPos;
            void main() { gl_Position = vec4(aPos, 0.0, 1.0); }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform float uTime;
            uniform vec2 uRes;
            void main() {
                vec2 uv = gl_FragCoord.xy / uRes;
                vec3 col = 0.5 + 0.5 * cos(uTime + uv.x * 6.28318 + vec3(0.0, 2.09439, 4.18879) + uv.y * 3.0);
                float band = smoothstep(0.45, 0.55, fract(uv.x + uv.y + uTime * 0.05));
                col = mix(col, col.bgr, band * 0.35);
                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
