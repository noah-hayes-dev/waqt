package dev.noah.waqt

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** One book, as the site describes it. Nothing here is hand-kept: the manifest is
 *  generated from the book pages by tools/make_manifest.py. */
data class Chapter(val n: Int, val title: String, val path: String)
data class Mark(val start: Int, val title: String)
data class Book(
    val slug: String,
    val title: String,
    val author: String,
    val category: String,
    val blurb: String,
    val cover: String,
    val page: String,
    val audio: String,
    val audioLabel: String,
    val marks: List<Mark>,
    val chapters: List<Chapter>
)

/**
 * The books as data. A copy ships inside the APK so the first launch is never an
 * empty grid, and the same file is fetched from the site so a book added later
 * appears without a new build. Nothing is rendered as a web page.
 */
object Library {

    private const val REMOTE = "https://noah-hayes-dev.github.io/waqt/library/books.json"
    private const val ASSET = "books.json"

    @Volatile
    var books: List<Book> = emptyList()
        private set

    fun bundled(context: Context): List<Book> {
        if (books.isNotEmpty()) return books
        val text = try {
            context.assets.open(ASSET).bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            ""
        }
        books = parse(text)
        return books
    }

    /** Fetch the live manifest on a thread of its own and hand back the list when
     *  it is newer than what we have. A failure is silent: the bundled copy stands. */
    fun refresh(context: Context, done: (List<Book>) -> Unit) {
        Thread {
            val fresh = try {
                val conn = URL(REMOTE).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 15000
                conn.requestMethod = "GET"
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                parse(body)
            } catch (e: Exception) {
                emptyList()
            }
            if (fresh.isNotEmpty() && fresh.map { it.slug } != books.map { it.slug }) {
                books = fresh
                try {
                    File(context.filesDir, ASSET).writeText(serialize(fresh))
                } catch (e: Exception) {
                    // a cache we cannot write is not a problem
                }
                done(fresh)
            }
        }.start()
    }

    fun find(slug: String): Book? = books.firstOrNull { it.slug == slug }

    private fun parse(text: String): List<Book> {
        if (text.isBlank()) return emptyList()
        return try {
            val root = JSONObject(text)
            val arr = root.optJSONArray("books") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val slug = o.optString("slug")
                val title = o.optString("title")
                if (slug.isEmpty() || title.isEmpty()) return@mapNotNull null
                Book(
                    slug = slug,
                    title = title,
                    author = o.optString("author"),
                    category = o.optString("category"),
                    blurb = o.optString("blurb"),
                    cover = o.optString("cover"),
                    page = o.optString("page"),
                    audio = o.optString("audio"),
                    audioLabel = o.optString("audioLabel"),
                    marks = marks(o.optJSONArray("marks")),
                    chapters = chapters(o.optJSONArray("chapters"))
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun marks(arr: JSONArray?): List<Mark> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Mark(o.optInt("start"), o.optString("title"))
        }
    }

    private fun chapters(arr: JSONArray?): List<Chapter> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Chapter(o.optInt("n"), o.optString("title"), o.optString("path"))
        }
    }

    private fun serialize(list: List<Book>): String {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("slug", b.slug); put("title", b.title); put("author", b.author)
                put("category", b.category); put("blurb", b.blurb); put("cover", b.cover)
                put("page", b.page); put("audio", b.audio); put("audioLabel", b.audioLabel)
            })
        }
        return JSONObject().put("books", arr).toString()
    }
}
