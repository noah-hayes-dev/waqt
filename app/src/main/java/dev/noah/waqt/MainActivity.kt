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
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The library, natively: a grid of covers, drawn from the manifest. No web view,
 * no page rendering, nothing here that could be mistaken for the site in a frame.
 *
 * Slice one. The book screen opens on a tap; the reader, the player and the films
 * are the slices that follow.
 */
class MainActivity : Activity() {

    private lateinit var grid: GridView
    private lateinit var count: TextView
    private var books: List<Book> = emptyList()

    private val paper = Color.parseColor("#f1e9dc")
    private val ink = Color.parseColor("#171310")
    private val muted = Color.parseColor("#6f6252")
    private val accent = Color.parseColor("#a8451b")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        books = Library.bundled(this)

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
            setPadding(dp(20), dp(4), dp(20), dp(14))
        }
        root.addView(count)

        grid = GridView(this).apply {
            numColumns = 3
            horizontalSpacing = dp(10)
            verticalSpacing = dp(16)
            setPadding(dp(16), 0, dp(16), dp(28))
            clipToPadding = false
            setBackgroundColor(paper)
            adapter = GridAdapter()
        }
        root.addView(grid, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        setContentView(root)
        showCount()

        Library.refresh(this) { fresh ->
            runOnUiThread {
                books = fresh
                (grid.adapter as BaseAdapter).notifyDataSetChanged()
                showCount()
            }
        }
    }

    private fun showCount() {
        count.text = if (books.isEmpty()) "The shelf is loading" else "${books.size} books"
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
            val cover = ImageView(this@MainActivity).apply {
                setBackgroundColor(Color.parseColor("#e3d8c6"))
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Cover of ${book.title} by ${book.author}"
            }
            cell.addView(cover, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150)))
            cell.addView(TextView(this@MainActivity).apply {
                text = book.title
                setTextColor(ink)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                setPadding(0, dp(6), 0, 0)
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            cell.addView(TextView(this@MainActivity).apply {
                text = book.author
                setTextColor(muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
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
