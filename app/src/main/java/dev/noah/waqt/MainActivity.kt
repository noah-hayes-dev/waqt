package dev.noah.waqt

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The library and the films, both native, one screen with two tabs.
 *
 * Slice one was the grid; the book screen, the reader, the player and the films
 * hang off it, and every screen leads back here.
 */
class MainActivity : Activity() {

    private lateinit var grid: GridView
    private lateinit var filmsList: LinearLayout
    private lateinit var filmsScroll: ScrollView
    private lateinit var booksTab: TextView
    private lateinit var filmsTab: TextView
    private lateinit var count: TextView
    private var books: List<Book> = emptyList()
    private var films: List<Film> = emptyList()
    private var showingFilms = false

    private val paper = Color.parseColor("#f1e9dc")
    private val ink = Color.parseColor("#171310")
    private val muted = Color.parseColor("#6f6252")
    private val accent = Color.parseColor("#a8451b")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        books = Library.bundled(this)
        films = Films.bundled(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(paper)
            setPadding(0, dp(18), 0, 0)
        }

        root.addView(TextView(this).apply {
            text = "Waqt"
            setTextColor(ink)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            setPadding(dp(20), 0, dp(20), 0)
        })

        count = TextView(this).apply {
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(20), dp(2), dp(20), dp(10))
        }
        root.addView(count)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(20), 0, dp(20), dp(12))
        }
        booksTab = tab("Books") { show(false) }
        filmsTab = tab("Films") { show(true) }
        tabs.addView(booksTab)
        tabs.addView(filmsTab)
        root.addView(tabs)

        val content = FrameLayout(this)

        grid = GridView(this).apply {
            numColumns = 3
            horizontalSpacing = dp(10)
            verticalSpacing = dp(16)
            setPadding(dp(16), 0, dp(16), dp(28))
            clipToPadding = false
            setBackgroundColor(paper)
            adapter = GridAdapter()
        }
        content.addView(grid, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        filmsList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(28))
        }
        filmsScroll = ScrollView(this).apply {
            setBackgroundColor(paper)
            visibility = View.GONE
            addView(filmsList)
        }
        content.addView(filmsScroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        root.addView(content, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        setContentView(root)
        renderFilms()
        show(false)

        Library.refresh(this) { fresh ->
            runOnUiThread {
                books = fresh
                (grid.adapter as BaseAdapter).notifyDataSetChanged()
                countNow()
            }
        }
    }

    private fun tab(label: String, onTap: () -> Unit): TextView = TextView(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setPadding(0, dp(6), dp(22), dp(6))
        setOnClickListener { onTap() }
    }

    private fun show(filmsNow: Boolean) {
        showingFilms = filmsNow
        grid.visibility = if (filmsNow) View.GONE else View.VISIBLE
        filmsScroll.visibility = if (filmsNow) View.VISIBLE else View.GONE
        booksTab.setTextColor(if (filmsNow) muted else accent)
        filmsTab.setTextColor(if (filmsNow) accent else muted)
        countNow()
    }

    private fun countNow() {
        count.text = if (showingFilms) {
            if (films.isEmpty()) "No films yet" else if (films.size == 1) "1 film" else "${films.size} films"
        } else {
            if (books.isEmpty()) "The shelf is loading" else "${books.size} books"
        }
    }

    private fun renderFilms() {
        filmsList.removeAllViews()
        films.forEach { film ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(14), 0, dp(14))
                gravity = Gravity.CENTER_VERTICAL
            }
            val poster = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(Color.parseColor("#e3d8c6"))
                contentDescription = "Poster of ${film.title}"
            }
            row.addView(poster, LinearLayout.LayoutParams(dp(58), dp(87)).apply {
                rightMargin = dp(14)
            })
            Covers.into(this, poster, film.poster, "film-" + film.slug)

            val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            column.addView(TextView(this).apply {
                text = film.title
                setTextColor(ink)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            })
            if (film.sub.isNotEmpty()) {
                column.addView(TextView(this).apply {
                    text = film.sub
                    setTextColor(muted)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setPadding(0, dp(2), 0, 0)
                })
            }
            if (film.length.isNotEmpty()) {
                column.addView(TextView(this).apply {
                    text = "▶  " + film.length
                    setTextColor(accent)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setPadding(0, dp(6), 0, 0)
                })
            }
            row.addView(column, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.setOnClickListener {
                startActivity(Intent(this, FilmActivity::class.java)
                    .putExtra(FilmActivity.SLUG, film.slug))
            }
            filmsList.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private inner class GridAdapter : BaseAdapter() {
        override fun getCount(): Int = books.size
        override fun getItem(position: Int): Any = books[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val book = books[position]
            val cell = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val frame = FrameLayout(this@MainActivity).apply {
                setBackgroundColor(Color.parseColor("#e3d8c6"))
                clipChildren = true
                clipToPadding = true
            }
            val cover = ImageView(this@MainActivity).apply {
                setBackgroundColor(Color.parseColor("#e3d8c6"))
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Cover of ${book.title} by ${book.author}"
            }
            // The cover fills a frame of a fixed height and is drawn taller than
            // the frame, anchored at the top, so every cover has the same height
            // and the strip of source text at the bottom of the Gutenberg cards
            // is cropped away instead of showing.
            frame.addView(cover, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(200), Gravity.TOP))
            cell.addView(frame, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150)))
            cell.addView(TextView(this@MainActivity).apply {
                text = book.title
                setTextColor(ink)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                setPadding(0, dp(6), 0, 0)
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                height = dp(40)
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)))
            cell.addView(TextView(this@MainActivity).apply {
                text = book.author
                setTextColor(muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                height = dp(16)
            }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(16)))
            Covers.into(this@MainActivity, cover, book.cover, book.slug)
            cell.setOnClickListener {
                startActivity(Intent(this@MainActivity, BookActivity::class.java)
                    .putExtra(BookActivity.SLUG, book.slug))
            }
            return cell
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
