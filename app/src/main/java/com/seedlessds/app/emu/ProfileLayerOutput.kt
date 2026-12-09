package com.seedlessds.app.emu

import android.opengl.GLES20.*
import com.seedlessds.app.layouteditor.domain.model.layout.BackgroundMode
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal data class LayerBackground(val bitmap: android.graphics.Bitmap, val mode: BackgroundMode)

internal class ProfileLayerOutput {
    private val framebuffer = IntArray(1)
    private val texture = IntArray(1)
    private val backgroundTexture = IntArray(1)
    private var loadedBackground: LayerBackground? = null
    private var backgroundRect = FloatArray(4)
    private val vertex = IntArray(1)
    private var program = 0
    private var width = 0
    private var height = 0
    private var uv = 0
    private var opacity = 0

    fun release() {
        glDeleteFramebuffers(1, framebuffer, 0)
        glDeleteTextures(1, texture, 0)
        glDeleteTextures(1, backgroundTexture, 0)
        backgroundTexture[0] = 0
        loadedBackground = null
        glDeleteBuffers(1, vertex, 0)
        glDeleteProgram(program)
        framebuffer[0] = 0
        texture[0] = 0
        vertex[0] = 0
        program = 0
        width = 0
        height = 0
    }

    fun prepare(layers: ProfileLayers): Boolean {
        if (width == layers.atlasWidth && height == layers.atlasHeight) return true
        val oldBuffer = IntArray(1)
        glGetIntegerv(GL_ARRAY_BUFFER_BINDING, oldBuffer, 0)
        if (program == 0 && !build()) return false
        glBindBuffer(GL_ARRAY_BUFFER, oldBuffer[0])
        if (framebuffer[0] == 0) glGenFramebuffers(1, framebuffer, 0)
        glDeleteTextures(1, texture, 0)
        glGenTextures(1, texture, 0)
        glBindTexture(GL_TEXTURE_2D, texture[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, layers.atlasWidth, layers.atlasHeight, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer[0])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture[0], 0)
        val ready = glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        width = if (ready) layers.atlasWidth else 0
        height = if (ready) layers.atlasHeight else 0
        return ready
    }

    fun bind() {
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer[0])
        glViewport(0, 0, width, height)
        com.seedlessds.app.SeedlessBridge.fboDest(framebuffer[0])
    }

    fun present(layers: ProfileLayers, background: LayerBackground?, destination: Int, rendererBuffer: Int, flip: Boolean = false,
                sizeFilter: ProfileSizeFilter? = null, top: Int = 0, bottom: Int = 0, sw: Int = 0, sh: Int = 0) {
        com.seedlessds.app.SeedlessBridge.fboDest(destination)
        glBindFramebuffer(GL_FRAMEBUFFER, destination)
        glUseProgram(program)
        glActiveTexture(GL_TEXTURE0)
        glBindBuffer(GL_ARRAY_BUFFER, vertex[0])
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0)
        if (background != null) {
            if (background !== loadedBackground) loadBackground(background, layers)
            glBindTexture(GL_TEXTURE_2D, backgroundTexture[0])
            val r = backgroundRect
            glViewport(r[0].toInt(), if (flip) r[1].toInt() else layers.height - r[1].toInt() - r[3].toInt(), r[2].toInt(), r[3].toInt())
            glUniform4f(uv, 0f, if (flip) 0f else 1f, 1f, if (flip) 1f else -1f)
            glUniform1f(opacity, 1f)
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        } else loadedBackground = null
        glBindTexture(GL_TEXTURE_2D, texture[0])
        glEnable(GL_BLEND)
        glBlendEquation(GL_FUNC_ADD)
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        for (layer in layers.backToFront) {
            val source = layers.source(layer)
            val r = layer.rect
            glViewport(r.x, if (flip) r.y else layers.height - r.bottom, r.width, r.height)
            if ((source.width != r.width || source.height != r.height) &&
                sizeFilter?.draw(layer, if (layer.bottom) bottom else top, sw, sh, rendererBuffer) == true) {
                glUseProgram(program)
                glBindBuffer(GL_ARRAY_BUFFER, vertex[0])
                glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0)
                glBindTexture(GL_TEXTURE_2D, texture[0])
                glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
                continue
            }
            val start = if (flip) source.y else source.bottom
            val span = if (flip) -source.height else source.height
            glUniform4f(uv, 0f, 1f - start.toFloat() / height, source.width.toFloat() / width, span.toFloat() / height)
            glUniform1f(opacity, layer.alpha)
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        }
        glDisableVertexAttribArray(0)
        glDisable(GL_BLEND)
        glBindBuffer(GL_ARRAY_BUFFER, rendererBuffer)
        glBindTexture(GL_TEXTURE_2D, 0)
        glUseProgram(0)
        glViewport(0, 0, layers.width, layers.height)
    }


    private fun loadBackground(background: LayerBackground, layers: ProfileLayers) {
        if (backgroundTexture[0] == 0) glGenTextures(1, backgroundTexture, 0)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, backgroundTexture[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        android.opengl.GLUtils.texImage2D(GL_TEXTURE_2D, 0, background.bitmap, 0)
        val w = layers.width.toFloat()
        val h = layers.height.toFloat()
        val scale = minOf(w / background.bitmap.width, h / background.bitmap.height)
        val bw = background.bitmap.width * scale
        val bh = background.bitmap.height * scale
        val cx = (w - bw) / 2
        val cy = (h - bh) / 2
        backgroundRect = when (background.mode) {
            BackgroundMode.STRETCH -> floatArrayOf(0f, 0f, w, h)
            BackgroundMode.FIT_LEFT -> floatArrayOf(0f, cy, bw, bh)
            BackgroundMode.FIT_RIGHT -> floatArrayOf(w - bw, cy, bw, bh)
            BackgroundMode.FIT_TOP -> floatArrayOf(cx, 0f, bw, bh)
            BackgroundMode.FIT_BOTTOM -> floatArrayOf(cx, h - bh, bw, bh)
            BackgroundMode.FIT_CENTER -> floatArrayOf(cx, cy, bw, bh)
        }
        loadedBackground = background
    }

    private fun build(): Boolean {
        fun shader(type: Int, source: String): Int {
            val shader = glCreateShader(type)
            glShaderSource(shader, source)
            glCompileShader(shader)
            return shader
        }
        val vs = shader(GL_VERTEX_SHADER, "attribute vec2 pos;varying vec2 coord;void main(){coord=pos*.5+.5;gl_Position=vec4(pos,0.,1.);}")
        val fs = shader(GL_FRAGMENT_SHADER, "precision mediump float;uniform sampler2D tex;uniform vec4 uv;uniform float opacity;varying vec2 coord;void main(){gl_FragColor=vec4(texture2D(tex,uv.xy+uv.zw*coord).rgb,opacity);}")
        program = glCreateProgram()
        glAttachShader(program, vs)
        glAttachShader(program, fs)
        glBindAttribLocation(program, 0, "pos")
        glLinkProgram(program)
        glDeleteShader(vs)
        glDeleteShader(fs)
        val linked = IntArray(1)
        glGetProgramiv(program, GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) { release(); return false }
        uv = glGetUniformLocation(program, "uv")
        opacity = glGetUniformLocation(program, "opacity")
        val data = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
        data.put(floatArrayOf(-1f,-1f,1f,-1f,-1f,1f,1f,1f)).position(0)
        glGenBuffers(1, vertex, 0)
        glBindBuffer(GL_ARRAY_BUFFER, vertex[0])
        glBufferData(GL_ARRAY_BUFFER, 32, data, GL_STATIC_DRAW)
        return true
    }
}
