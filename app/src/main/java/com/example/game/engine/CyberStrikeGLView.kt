package com.example.game.engine

import android.content.Context
import android.opengl.GLSurfaceView

class CyberStrikeGLView(
    context: Context,
    val renderer: GameRenderer,
) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
