package com.m7md.wallrotator.engine

import android.graphics.Canvas
import android.graphics.Rect
import android.view.Surface
import android.view.SurfaceHolder

/** Minimal SurfaceHolder around an ImageReader surface; ExoPlayer reads the size from it. */
internal class FixedSizeSurfaceHolder(
    private val surface: Surface,
    private val width: Int,
    private val height: Int,
) : SurfaceHolder {

    private val callbacks = ArrayList<SurfaceHolder.Callback>()

    override fun addCallback(callback: SurfaceHolder.Callback) {
        callbacks.add(callback)
    }

    override fun removeCallback(callback: SurfaceHolder.Callback) {
        callbacks.remove(callback)
    }

    override fun isCreating(): Boolean = false

    @Deprecated("Ignored by the platform since API 11")
    override fun setType(type: Int) {
        // No-op: ignored by the platform.
    }

    override fun setFixedSize(width: Int, height: Int) {
        // No-op: the ImageReader size is fixed.
    }

    override fun setSizeFromLayout() {
        // No-op: not attached to a layout.
    }

    override fun setFormat(format: Int) {
        // No-op: the ImageReader format is fixed.
    }

    override fun setKeepScreenOn(screenOn: Boolean) {
        // No-op: a wallpaper never keeps the screen on.
    }

    override fun lockCanvas(): Canvas? = null

    override fun lockCanvas(dirty: Rect?): Canvas? = null

    override fun unlockCanvasAndPost(canvas: Canvas) {
        // No-op: lockCanvas() never returns a canvas.
    }

    override fun getSurfaceFrame(): Rect = Rect(0, 0, width, height)

    override fun getSurface(): Surface = surface

    fun notifyDestroyed() {
        ArrayList(callbacks).forEach { it.surfaceDestroyed(this) }
        callbacks.clear()
    }
}
