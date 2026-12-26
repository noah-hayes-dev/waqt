package dev.noah.waqt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Cover images, fetched once and kept. Small on purpose: three downloads at a
 * time, a memory cache, and a file cache under the app's own cache directory so
 * a second launch does not touch the network for a cover it already has.
 */
object Covers {

    private val memory = object : LruCache<String, Bitmap>(48) {
        override fun sizeOf(key: String, value: Bitmap) = 1
    }
    private val pool = Executors.newFixedThreadPool(3)

    fun into(context: Context, view: ImageView, url: String, tag: String) {
        if (url.isEmpty()) return
        view.tag = tag
        memory.get(url)?.let { view.setImageBitmap(it); return }
        val cached = File(cacheDir(context), name(url))
        if (cached.isFile) {
            val bmp = BitmapFactory.decodeFile(cached.absolutePath)
            if (bmp != null) {
                memory.put(url, bmp)
                view.setImageBitmap(bmp)
                return
            }
        }
        pool.execute {
            val bmp = download(url)
            if (bmp != null) {
                memory.put(url, bmp)
                try {
                    File(cacheDir(context), name(url)).outputStream().use {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, it)
                    }
                } catch (e: Exception) {
                    // caching is a bonus, not a requirement
                }
                view.post {
                    if (view.tag == tag) view.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun cacheDir(context: Context): File {
        val d = File(context.cacheDir, "covers")
        if (!d.isDirectory) d.mkdirs()
        return d
    }

    private fun name(url: String): String =
        url.hashCode().toString() + "-" + url.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun download(url: String): Bitmap? = try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        val bytes = conn.inputStream.use { it.readBytes() }
        conn.disconnect()
        // covers are 1200x1800 at most; halving them keeps the grid light
        val opts = BitmapFactory.Options()
        opts.inSampleSize = 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (e: Exception) {
        null
    }
}
