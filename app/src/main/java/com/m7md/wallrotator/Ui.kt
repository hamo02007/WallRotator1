package com.m7md.wallrotator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.LruCache
import android.widget.FrameLayout
import android.widget.ImageView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object Bg {
    val io: ExecutorService = Executors.newSingleThreadExecutor()
}

/** إطار بنسبة شاشة موبايل 9:16 */
class RatioFrameLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = w * 16 / 9
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
        )
    }
}

class ThumbLoader(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    fun load(set: String, id: String, iv: ImageView) {
        val key = "$set/$id"
        iv.tag = key
        cache.get(key)?.let { iv.setImageBitmap(it); iv.alpha = 1f; return }
        iv.setImageDrawable(null)
        pool.execute {
            val thumb = ImageStore.thumbFile(app, set, id)
            val bmp = if (thumb.exists()) BitmapFactory.decodeFile(thumb.path)
            else BitmapUtils.decodeFileFor(ImageStore.imageFile(app, set, id), 216, 384)
            if (bmp != null) {
                cache.put(key, bmp)
                main.post {
                    if (iv.tag == key) {
                        iv.alpha = 0f
                        iv.setImageBitmap(bmp)
                        iv.animate().alpha(1f).setDuration(160).start()
                    }
                }
            }
        }
    }

    fun evict(set: String, id: String) { cache.remove("$set/$id") }

    fun shutdown() { pool.shutdownNow() }
}
