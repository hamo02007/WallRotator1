package com.m7md.wallrotator

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** بننسخ الصور جوه التطبيق علشان تفضل موجودة حتى لو اتمسحت من المعرض */
object ImageStore {
    const val SYNC = "sync"
    const val HOME = "home"
    const val LOCK = "lock"
    val ALL_SETS = listOf(SYNC, HOME, LOCK)

    const val MIN = 3
    const val MAX = 100

    private const val MAX_STORED_DIM = 2560
    private const val THUMB_W = 216
    private const val THUMB_H = 384

    private fun dir(c: Context, set: String) =
        File(c.filesDir, "images/$set").apply { mkdirs() }

    private fun thumbDir(c: Context, set: String) =
        File(c.filesDir, "thumbs/$set").apply { mkdirs() }

    fun imageFile(c: Context, set: String, id: String) = File(dir(c, set), "$id.jpg")
    fun thumbFile(c: Context, set: String, id: String) = File(thumbDir(c, set), "$id.jpg")

    fun list(c: Context, set: String): List<String> =
        Prefs(c).order(set).filter { imageFile(c, set, it).exists() }

    fun count(c: Context, set: String) = list(c, set).size

    fun import(
        c: Context,
        set: String,
        uris: List<Uri>,
        progress: (done: Int, total: Int) -> Unit
    ): Int {
        val prefs = Prefs(c)
        val order = list(c, set).toMutableList()
        val room = (MAX - order.size).coerceAtLeast(0)
        val todo = uris.take(room)
        var added = 0
        todo.forEachIndexed { i, uri ->
            progress(i, todo.size)
            val id = UUID.randomUUID().toString().replace("-", "").take(16)
            try {
                val full = BitmapUtils.decodeUri(c, uri, MAX_STORED_DIM) ?: return@forEachIndexed
                FileOutputStream(imageFile(c, set, id)).use {
                    full.compress(Bitmap.CompressFormat.JPEG, 93, it)
                }
                val thumb = BitmapUtils.centerCrop(full, THUMB_W, THUMB_H)
                FileOutputStream(thumbFile(c, set, id)).use {
                    thumb.compress(Bitmap.CompressFormat.JPEG, 85, it)
                }
                if (thumb !== full) thumb.recycle()
                full.recycle()
                order.add(id)
                added++
            } catch (_: Throwable) {
                imageFile(c, set, id).delete()
                thumbFile(c, set, id).delete()
            }
        }
        progress(todo.size, todo.size)
        prefs.setOrder(set, order)
        return added
    }

    fun remove(c: Context, set: String, id: String) {
        imageFile(c, set, id).delete()
        thumbFile(c, set, id).delete()
        val p = Prefs(c)
        p.setOrder(set, p.order(set).filter { it != id })
    }

    fun clear(c: Context, set: String) {
        dir(c, set).listFiles()?.forEach { it.delete() }
        thumbDir(c, set).listFiles()?.forEach { it.delete() }
        val p = Prefs(c)
        p.setOrder(set, emptyList())
        p.resetSet(set)
    }
}
