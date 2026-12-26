package dev.noah.waqt

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The reader: one chapter at a time, laid out and paginated by our own view.
 * Type size, light or dark, and the place he stopped all persist per book.
 */
class ReaderActivity : Activity() {

    private lateinit var page: PageView
    private lateinit var bar: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var body: LinearLayout

    private var slug = ""
    private var chapters: List<TextChapter> = emptyList()
    private var index = 0
    private var resumeAt = 0

    private data class TextChapter(val n: Int, val title: String, val text: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        slug = intent.getStringExtra(SLUG) ?: ""
        index = intent.getIntExtra(CHAPTER, 0)
        android.util.Log.d("waqt", "reader opened: slug=" + slug + " chapter=" + index)

        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(8), dp(6))
        }
        titleView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        bar.addView(chip("←") { finish() })
        titleView.text = "…"
        bar.addView(titleView)
        if (Library.find(slug)?.audio?.isNotEmpty() == true) {
            bar.addView(chip("Listen") {
                startActivity(android.content.Intent(this, PlayerActivity::class.java)
                    .putExtra(PlayerActivity.SLUG, slug))
            })
        }
        bar.addView(chip("A−") { setFont(Prefs.fontSp(this) - 1f) })
        bar.addView(chip("A+") { setFont(Prefs.fontSp(this) + 1f) })
        bar.addView(chip("◐") { toggleTheme() })

        page = PageView(this).apply {
            setPadding(dp(24), dp(12), dp(24), dp(20))
            onPage = { _, _, offset ->
                if (chapters.isNotEmpty()) {
                    Prefs.savePosition(this@ReaderActivity, slug, index, offset)
                    titleView.text = chapters[index].title
                }
            }
            onEdge = { forward -> turnChapter(forward) }
        }

        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(page, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        setContentView(body)
        paint()
        load()
    }

    private fun load() {
        val remembered = Prefs.position(this, slug)
        if (remembered != null && index == 0 && remembered.first > 0) index = remembered.first
        resumeAt = remembered?.second ?: 0

        val cache = File(filesDir, "text-$slug.json")
        val local = if (cache.isFile) cache.readText() else null
        if (local != null && parse(local)) return

        Thread {
            val text = try {
                val conn = URL(TEXT + slug + ".json").openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 20000
                val s = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                s
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (text != null && parse(text)) {
                    try {
                        cache.writeText(text)
                    } catch (e: Exception) {
                        // a cache we cannot write is not a problem
                    }
                } else {
                    titleView.text = "This chapter could not be loaded."
                }
            }
        }.start()
    }

    private fun parse(json: String): Boolean {
        val list = try {
            val arr = JSONObject(json).optJSONArray("chapters") ?: return false
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val paras = o.optJSONArray("paragraphs") ?: return@mapNotNull null
                val sb = StringBuilder()
                for (p in 0 until paras.length()) {
                    sb.append(paras.optString(p)).append("\n\n")
                }
                TextChapter(o.optInt("n"), o.optString("title"), sb.toString().trim())
            }
        } catch (e: Exception) {
            return false
        }
        if (list.isEmpty()) return false
        chapters = list
        if (index >= chapters.size) index = 0
        show(resumeAt)
        return true
    }

    private fun show(offset: Int) {
        if (chapters.isEmpty()) return
        val chapter = chapters[index]
        titleView.text = chapter.title
        page.setText(chapter.text, Prefs.fontSp(this), ink(), serif(), offset)
    }

    private fun turnChapter(forward: Boolean) {
        val next = if (forward) index + 1 else index - 1
        if (next < 0 || next >= chapters.size) return
        index = next
        show(0)
        Prefs.savePosition(this, slug, index, 0)
    }

    private fun setFont(size: Float) {
        val keep = page.offset()
        Prefs.setFontSp(this, size)
        page.setText(chapters.getOrNull(index)?.text ?: "", Prefs.fontSp(this), ink(), serif(), keep)
    }

    private fun toggleTheme() {
        Prefs.setDarkOverride(this, !Prefs.isDark(this))
        paint()
        show(page.offset())
    }

    private fun paint() {
        val dark = Prefs.isDark(this)
        val bg = Color.parseColor(if (dark) "#14110e" else "#f1e9dc")
        body.setBackgroundColor(bg)
        bar.setBackgroundColor(bg)
        titleView.setTextColor(Color.parseColor(if (dark) "#8f8375" else "#6f6252"))
        page.setText(chapters.getOrNull(index)?.text ?: "", Prefs.fontSp(this), ink(), serif(), page.offset())
        for (i in 0 until bar.childCount) {
            (bar.getChildAt(i) as? TextView)?.setTextColor(Color.parseColor(if (dark) "#d9cfc0" else "#3a2f26"))
        }
    }

    private fun ink(): Int = Color.parseColor(if (Prefs.isDark(this)) "#e8e0d2" else "#171310")

    private fun serif(): Typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)

    private fun chip(label: String, onTap: () -> Unit): TextView = TextView(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(10), dp(12), dp(10))
        setOnClickListener { onTap() }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val SLUG = "slug"
        const val CHAPTER = "chapter"
        private const val TEXT = "https://noah-hayes-dev.github.io/waqt/library/text/"
    }
}
