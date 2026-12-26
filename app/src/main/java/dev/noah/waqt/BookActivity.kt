package dev.noah.waqt

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * One book, natively: the cover, who wrote it, what it is, and its chapters.
 * A chapter opens the reader; Listen opens the player, and only when the
 * manifest has a recording for this book.
 */
class BookActivity : Activity() {

    private val paper = Color.parseColor("#f1e9dc")
    private val ink = Color.parseColor("#171310")
    private val muted = Color.parseColor("#6f6252")
    private val accent = Color.parseColor("#a8451b")
    private var slug = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        slug = intent.getStringExtra(SLUG) ?: ""
        val book = Library.find(slug) ?: Library.bundled(this).firstOrNull { it.slug == slug }

        val scroll = ScrollView(this).apply { setBackgroundColor(paper) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(36))
        }
        scroll.addView(root)

        if (book == null) {
            root.addView(TextView(this).apply {
                text = "That book is not in the shelf."
                setTextColor(ink)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            })
            setContentView(scroll)
            return
        }

        root.addView(TextView(this).apply {
            text = "← Library"
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(0, 0, 0, dp(16))
            setOnClickListener { finish() }
        })

        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.parseColor("#e3d8c6"))
            contentDescription = "Cover of ${book.title}"
        }
        root.addView(cover, LinearLayout.LayoutParams(dp(150), dp(225)).apply {
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(18)
        })
        Covers.into(this, cover, book.cover, book.slug)

        root.addView(TextView(this).apply {
            text = book.title
            setTextColor(ink)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        })
        root.addView(TextView(this).apply {
            text = listOf(book.author, book.category).filter { it.isNotEmpty() }.joinToString(" · ")
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(0, dp(4), 0, dp(14))
        })
        if (book.blurb.isNotEmpty()) {
            root.addView(TextView(this).apply {
                text = book.blurb
                setTextColor(Color.parseColor("#2a211a"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                setLineSpacing(dp(4).toFloat(), 1f)
                setPadding(0, 0, 0, dp(18))
            })
        }

        if (book.audio.isNotEmpty()) {
            root.addView(TextView(this).apply {
                text = "▶  Listen" + if (book.audioLabel.isNotEmpty()) " · " + book.audioLabel else ""
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                gravity = android.view.Gravity.CENTER
                setPadding(dp(18), dp(14), dp(18), dp(14))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(accent)
                }
                setOnClickListener {
                    startActivity(android.content.Intent(this@BookActivity, PlayerActivity::class.java)
                        .putExtra(PlayerActivity.SLUG, book.slug))
                }
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(18)
            })
        }

        if (book.chapters.isNotEmpty()) {
            root.addView(TextView(this).apply {
                text = "${book.chapters.size} chapters"
                setTextColor(muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, 0, 0, dp(8))
            })
            book.chapters.forEachIndexed { i, chapter ->
                val open: () -> Unit = {
                    startActivity(android.content.Intent(this@BookActivity, ReaderActivity::class.java)
                        .putExtra(ReaderActivity.SLUG, book.slug)
                        .putExtra(ReaderActivity.CHAPTER, i))
                }
                val number = TextView(this).apply {
                    text = chapter.n.toString()
                    setTextColor(accent)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    width = dp(28)
                }
                val name = TextView(this).apply {
                    text = Titles.clean(chapter.title, chapter.n)
                    setTextColor(ink)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                root.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(14), 0, dp(14))
                    minimumHeight = dp(48)
                    isClickable = true
                    isFocusable = true
                    addView(number)
                    addView(name)
                    // The row, and both of its children, open the chapter: a tap
                    // anywhere on the line works, not only on the gap between
                    // the number and the title.
                    setOnClickListener { open() }
                    number.setOnClickListener { open() }
                    name.setOnClickListener { open() }
                })
            }
        }

        setContentView(scroll)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        // Coming back from the reader: nothing to redraw, but a log line here
        // proves in logcat that the screen came back rather than crashed.
        android.util.Log.d("waqt", "book screen resumed: " + slug)
    }

    companion object {
        const val SLUG = "slug"
    }
}
