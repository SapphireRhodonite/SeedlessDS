package com.seedlessds.app.emu

import android.opengl.GLES20.*
import com.seedlessds.app.filesystem.PathCache
import java.io.File

internal class ProfileSizeFilter {
    private var name: String? = null
    private var program = 0
    val available: Boolean get() = program != 0
    private var sourceSize = -1
    private var targetSize = -1

    fun release() {
        if (program != 0) glDeleteProgram(program)
        program = 0
        name = null
    }

    fun select(filter: String) {
        if (filter == name) return
        release()
        name = filter
        if (filter !in sizeDependent) return
        val recipe = read("$filter.dfx") ?: return
        val pass = block(recipe, "pass")
        val shader = pass.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("shader=") }
            ?.substringAfter('=')?.takeIf { it.matches(Regex("[a-zA-Z0-9_+-]+\\.dsd")) } ?: return
        val source = read(shader) ?: return
        val shared = block(recipe, "header")
        val vs = compile(GL_VERTEX_SHADER, block(recipe, "vheader") + shared + block(source, "vertex"))
        val fs = compile(GL_FRAGMENT_SHADER, block(recipe, "fheader") + shared + block(source, "fragment"))
        if (vs != 0 && fs != 0) {
            program = glCreateProgram()
            glAttachShader(program, vs)
            glAttachShader(program, fs)
            glBindAttribLocation(program, 0, "a_vertex_coordinate")
            glBindAttribLocation(program, 1, "a_texture_coordinate")
            glLinkProgram(program)
            val status = IntArray(1)
            glGetProgramiv(program, GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                com.seedlessds.app.AppLog.w("reconDS", "Layout filter link failed: " + glGetProgramInfoLog(program))
                glDeleteProgram(program)
                program = 0
            } else {
                sourceSize = glGetUniformLocation(program, "u_texture_size")
                targetSize = glGetUniformLocation(program, "u_target_size")
            }
        }
        if (vs != 0) glDeleteShader(vs)
        if (fs != 0) glDeleteShader(fs)
    }

    fun draw(layer: ProfileLayer, texture: Int, width: Int, height: Int, rendererBuffer: Int): Boolean {
        if (program == 0) return false
        glUseProgram(program)
        glBindBuffer(GL_ARRAY_BUFFER, rendererBuffer)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 144)
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 0, 2208)
        glUniform2f(targetSize, layer.rect.width.toFloat(), layer.rect.height.toFloat())
        glUniform4f(sourceSize, 1f / width, 1f / height, width.toFloat(), height.toFloat())
        glBindTexture(GL_TEXTURE_2D, texture)
        glBlendColor(0f, 0f, 0f, layer.alpha)
        glBlendFuncSeparate(GL_CONSTANT_ALPHA, GL_ONE_MINUS_CONSTANT_ALPHA, GL_CONSTANT_ALPHA, GL_ONE_MINUS_CONSTANT_ALPHA)
        glDrawArrays(GL_TRIANGLES, 0, 6)
        glDisableVertexAttribArray(1)
        return true
    }

    private fun read(name: String): String? {
        val handle = PathCache.open(PathCache.SYS_PREFIX + "shaders/" + name, "rb") ?: return null
        return try {
            val input = if (handle.fileFd < 0) File(handle.filePath).inputStream()
                else android.os.ParcelFileDescriptor.AutoCloseInputStream(android.os.ParcelFileDescriptor.adoptFd(handle.fileFd))
            input.bufferedReader().use { it.readText() }
        } catch (_: java.io.IOException) { null }
    }
    private fun block(text: String, tag: String): String =
        text.substringAfter("<$tag>", "").substringBefore("</$tag>").trim() + "\n"

    private fun compile(type: Int, source: String): Int {
        val shader = glCreateShader(type)
        glShaderSource(shader, source)
        glCompileShader(shader)
        val status = IntArray(1)
        glGetShaderiv(shader, GL_COMPILE_STATUS, status, 0)
        if (status[0] != 0) return shader
        com.seedlessds.app.AppLog.w("reconDS", "Layout filter compilation failed: " + glGetShaderInfoLog(shader))
        glDeleteShader(shader)
        return 0
    }

    private companion object {
        val sizeDependent = setOf("Scanline", "sharp_bilinear", "sharp_bilinear+nds_color")
    }
}
