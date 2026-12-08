package com.m7md.wallrotator.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.media.Image
import android.media.ImageReader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.ExoPlayer
import java.io.File

/**
 * Looping, muted video (skill §6). Frames go ExoPlayer → GL effects (center-crop) →
 * ImageReader → hardware Bitmap → engine Canvas, so the clock is drawn on top with the
 * same code as for images. (A Surface accepts only one producer, so ExoPlayer cannot share
 * the wallpaper surface with Canvas drawing.)
 */
@RequiresApi(Build.VERSION_CODES.Q)
@OptIn(UnstableApi::class)
internal class VideoFrameSource(
    context: Context,
    file: File,
    width: Int,
    height: Int,
    private val onFrame: (Bitmap) -> Unit,
    private val onError: () -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val reader: ImageReader = ImageReader.newInstance(
        width,
        height,
        PixelFormat.RGBA_8888,
        MAX_IMAGES,
        HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT,
    )
    private val holder = FixedSizeSurfaceHolder(reader.surface, width, height)
    private val heldImages = ArrayDeque<Image>()
    private var released = false
    private val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    init {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_ONE
        val effects: List<Effect> = listOf(
            Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
        )
        player.setVideoEffects(effects)
        player.setVideoSurfaceHolder(holder)
        player.addListener(
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Log.w(TAG, "Video playback failed", error)
                    if (!released) onError()
                }
            },
        )
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.playWhenReady = false
        player.prepare()
        reader.setOnImageAvailableListener({ source -> deliver(source) }, mainHandler)
    }

    fun play() {
        if (!released) player.play()
    }

    fun pause() {
        if (!released) player.pause()
    }

    fun release() {
        if (released) return
        released = true
        reader.setOnImageAvailableListener(null, null)
        player.clearVideoSurfaceHolder(holder)
        holder.notifyDestroyed()
        player.release()
        while (heldImages.isNotEmpty()) heldImages.removeFirst().close()
        reader.close()
    }

    private fun deliver(source: ImageReader) {
        if (released) return
        val image: Image = try {
            source.acquireLatestImage()
        } catch (error: IllegalStateException) {
            Log.w(TAG, "acquireLatestImage failed", error)
            null
        } ?: return

        val buffer: HardwareBuffer? = image.hardwareBuffer
        val bitmap: Bitmap? = buffer?.let { Bitmap.wrapHardwareBuffer(it, ColorSpace.get(ColorSpace.Named.SRGB)) }
        buffer?.close()
        if (bitmap == null) {
            image.close()
            return
        }
        heldImages.addLast(image)
        while (heldImages.size > HELD_FRAMES) heldImages.removeFirst().close()
        onFrame(bitmap)
    }

    private companion object {
        const val TAG = "VideoFrameSource"
        const val MAX_IMAGES = 5
        const val HELD_FRAMES = 2
    }
}
