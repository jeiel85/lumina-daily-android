package com.jeiel85.luminadaily

import android.content.Context
import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import java.nio.ByteBuffer
import javax.microedition.khronos.opengles.GL10

private class Program(c: Context, raw: Int) {
    private val id = glCreateProgram()
    private val slots = HashMap<String, Int>()

    init {
        val name = c.resources.getResourceEntryName(raw)
        val vert = """#version 300 es
            out vec2 vUv;
            void main(){ vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2); vUv=vec2(p.x,1.0-p.y); gl_Position=vec4(p*2.0-1.0,0.0,1.0); }"""
        val frag = c.resources.openRawResource(raw).bufferedReader().use { it.readText() }
        for ((type, src) in listOf(GL_VERTEX_SHADER to vert, GL_FRAGMENT_SHADER to frag)) {
            val s = glCreateShader(type); glShaderSource(s, src); glCompileShader(s)
            val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { "$name shader: " + glGetShaderInfoLog(s) }
            glAttachShader(id, s)
        }
        glLinkProgram(id)
        val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "$name program: " + glGetProgramInfoLog(id) }
    }

    fun use() = glUseProgram(id)
    fun slot(n: String) = slots.getOrPut(n) { glGetUniformLocation(id, n) }
}

/** paper.frag 를 돌리는 쪽. GL 스레드에서만 부른다. */
private class Plate(c: Context) {
    private val paper = Program(c, R.raw.paper)
    private val grain = Program(c, R.raw.grain)
    private val tex = IntArray(2) // 0 눌린 판, 1 종이결
    private var baked = Triple(0, 0, 0f)

    init {
        glGenTextures(2, tex, 0)
        for (t in tex) {
            glBindTexture(GL_TEXTURE_2D, t)
            for (q in intArrayOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, q, GL_LINEAR)
            for (q in intArrayOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) glTexParameteri(GL_TEXTURE_2D, q, GL_CLAMP_TO_EDGE)
        }
    }

    fun load(form: Bitmap) { glBindTexture(GL_TEXTURE_2D, tex[0]); GLUtils.texImage2D(GL_TEXTURE_2D, 0, form, 0) }

    /** 종이결은 크기가 바뀔 때만 다시 굽는다. 매 장면 계산하면 큰 화면에서 빛이 끊긴다. */
    private fun bake(w: Int, h: Int, dp: Float) {
        if (baked == Triple(w, h, dp)) return
        glBindTexture(GL_TEXTURE_2D, tex[1])
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        val fb = IntArray(1); glGenFramebuffers(1, fb, 0); glBindFramebuffer(GL_FRAMEBUFFER, fb[0])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex[1], 0)
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "grain program: framebuffer" }
        grain.use(); glUniform2f(grain.slot("uSize"), w.toFloat(), h.toFloat()); glUniform1f(grain.slot("uDpi"), dp)
        glDrawArrays(GL_TRIANGLES, 0, 3)
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glDeleteFramebuffers(1, fb, 0)
        baked = Triple(w, h, dp)
    }

    fun draw(w: Int, h: Int, dp: Float, l: Light, open: Float) {
        glViewport(0, 0, w, h); bake(w, h, dp)
        val u = paper::slot
        paper.use()
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, tex[1]); glUniform1i(u("uGrain"), 1)
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, tex[0]); glUniform1i(u("uPress"), 0)
        glUniform2f(u("uSize"), w.toFloat(), h.toFloat()); glUniform2f(u("uLight"), l.x, l.y)
        glUniform1f(u("uHeight"), l.height); glUniform1f(u("uOpen"), open); glUniform1f(u("uLamp"), l.lamp); glUniform1f(u("uDpi"), dp)
        glUniform3fv(u("uPaper"), 1, l.paper, 0); glUniform3fv(u("uSun"), 1, l.sun, 0); glUniform3fv(u("uShade"), 1, l.shade, 0)
        glUniform3f(u("uInk"), .12f, .115f, .13f)
        glDrawArrays(GL_TRIANGLES, 0, 3)
    }
}

/** 화면의 종이. 빛이나 판이 바뀔 때만 그린다. */
class PaperView(c: Context) : GLSurfaceView(c), GLSurfaceView.Renderer {
    @Volatile private var light = Light.now()
    @Volatile private var open = 0f
    @Volatile private var form: Bitmap? = null
    @Volatile private var fresh = false
    private var plate: Plate? = null
    private var w = 1
    private var h = 1
    private val dp = resources.displayMetrics.density

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 0, 0, 0)
        preserveEGLContextOnPause = true
        setRenderer(this)
        renderMode = RENDERMODE_WHEN_DIRTY
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun show(b: Bitmap) { form = b; fresh = true; requestRender() }
    fun light(l: Light, o: Float) { light = l; open = o; requestRender() }

    override fun onSurfaceCreated(gl: GL10?, config: javax.microedition.khronos.egl.EGLConfig?) { plate = Plate(context); fresh = form != null }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { w = width; h = height }
    override fun onDrawFrame(gl: GL10?) {
        val p = plate ?: return
        val b = form
        if (b == null) { glClearColor(.6f, .6f, .6f, 1f); glClear(GL_COLOR_BUFFER_BIT); return }
        if (fresh) { fresh = false; p.load(b) }
        p.draw(w, h, dp, light, open)
    }
}

/** 화면 없이 한 장 찍는다. 보내는 그림과 위젯이 쓴다. 메인 스레드에서 부르지 않는다. */
object Proof {
    fun print(c: Context, form: Bitmap, dp: Float, light: Light): Bitmap {
        val w = form.width; val h = form.height
        val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(EGL14.eglInitialize(d, IntArray(1), 0, IntArray(1), 0)) { "egl init" }
        val configs = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
        EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE), 0, configs, 0, 1, n, 0)
        check(n[0] > 0) { "egl config" }
        val ctx = EGL14.eglCreateContext(d, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        val surface = EGL14.eglCreatePbufferSurface(d, configs[0], intArrayOf(EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE), 0)
        try {
            check(EGL14.eglMakeCurrent(d, surface, surface, ctx)) { "egl current" }
            Plate(c).apply { load(form); draw(w, h, dp, light, 1f) }
            val buf = ByteBuffer.allocateDirect(w * h * 4); glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, buf)
            check(glGetError() == GL_NO_ERROR) { "gl read" }
            // GL 은 아래줄부터 읽는다
            val flipped = ByteArray(w * h * 4); for (y in 0 until h) { buf.position((h - 1 - y) * w * 4); buf.get(flipped, y * w * 4, w * 4) }
            return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(ByteBuffer.wrap(flipped)) }
        } finally {
            // 디스플레이는 화면의 GL 과 함께 쓰므로 terminate 하지 않는다
            EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(d, surface); EGL14.eglDestroyContext(d, ctx)
        }
    }
}
