package dev.noah.waqt

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * The player: one control, the cover small, the book and the chapter he is in,
 * and the chapter marks under it. Nothing else.
 */
class PlayerActivity : Activity() {

    private val paper = Color.parseColor("#f1e9dc")
    private val ink = Color.parseColor("#171310")
    private val muted = Color.parseColor("#6f6252")
    private val accent = Color.parseColor("#a8451b")

    private lateinit var cover: ImageView
    private lateinit var titleView: TextView
    private lateinit var chapterView: TextView
    private lateinit var big: TextView
    private lateinit var seek: SeekBar
    private lateinit var marks: LinearLayout
    private var book: Book? = null
    private var dragging = false

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 700)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val slug = intent.getStringExtra(SLUG) ?: ""
        val found = Library.find(slug) ?: Library.bundled(this).firstOrNull { it.slug == slug }
        if (found == null || found.audio.isEmpty()) {
            finish()
            return
        }
        book = found

        val scroll = ScrollView(this).apply { setBackgroundColor(paper) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(20), dp(24), dp(30))
        }
        scroll.addView(root)

        root.addView(TextView(this).apply {
            text = "←"
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(0, 0, 0, dp(6))
            setOnClickListener { finish() }
        })

        cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Cover of ${found.title}"
        }
        root.addView(cover, LinearLayout.LayoutParams(dp(112), dp(168)).apply {
            bottomMargin = dp(14)
        })
        Covers.into(this, cover, found.cover, found.slug)

        titleView = TextView(this).apply {
            text = found.title
            setTextColor(ink)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        root.addView(titleView)

        chapterView = TextView(this).apply {
            text = found.marks.firstOrNull()?.title ?: found.audioLabel
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(16))
        }
        root.addView(chapterView)

        big = TextView(this).apply {
            text = "▶"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accent)
            }
            setOnClickListener { toggle() }
        }
        root.addView(big, LinearLayout.LayoutParams(dp(78), dp(78)).apply {
            bottomMargin = dp(16)
        })

        seek = SeekBar(this).apply {
            max = 1000
            progress = 0
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(sb: SeekBar?) { dragging = true }
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    dragging = false
                    val d = PlayerService.current?.duration() ?: 0
                    if (d > 0) PlayerService.current?.seek((d.toLong() * (sb?.progress ?: 0)) / 1000)
                }
            })
        }
        root.addView(seek, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        })

        marks = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(marks, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        found.marks.forEachIndexed { i, mark ->
            val row = TextView(this).apply {
                text = mark.title
                setTextColor(muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener { PlayerService.current?.seek(mark.start * 1000L) }
            }
            marks.addView(row)
        }

        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        open()
    }

    private fun open() {
        val b = book ?: return
        val running = PlayerService.current
        if (running != null && running.playSlug() == b.slug) return
        startService(
            Intent(this, PlayerService::class.java)
                .setAction(PlayerService.ACTION_OPEN)
                .putExtra(PlayerService.EXTRA_SLUG, b.slug)
                .putExtra(PlayerService.EXTRA_URL, b.audio)
                .putExtra(PlayerService.EXTRA_TITLE, b.title)
                .putExtra(PlayerService.EXTRA_AT, -1L)
        )
    }

    private fun toggle() {
        val svc = PlayerService.current
        if (svc == null) {
            open()
            return
        }
        startService(
            Intent(this, PlayerService::class.java)
                .setAction(if (svc.isPlaying()) PlayerService.ACTION_PAUSE else PlayerService.ACTION_PLAY)
        )
        handler.postDelayed({ refresh() }, 200)
    }

    private fun refresh() {
        val svc = PlayerService.current
        val playing = svc?.isPlaying() == true
        big.text = if (playing) "❚❚" else "▶"
        val d = svc?.duration() ?: 0
        val pos = svc?.position() ?: 0
        if (!dragging && d > 0) {
            seek.progress = ((pos.toLong() * 1000) / d).toInt()
        }
        val chapter = svc?.chapterAt(pos) ?: 0
        val list = book?.marks ?: emptyList()
        if (list.isNotEmpty()) {
            chapterView.text = list.getOrNull(chapter)?.title ?: titleView.text
            for (i in 0 until marks.childCount) {
                (marks.getChildAt(i) as? TextView)?.setTextColor(if (i == chapter) accent else muted)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val SLUG = "slug"
    }
}
