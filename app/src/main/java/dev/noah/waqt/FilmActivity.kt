package dev.noah.waqt

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.TextView
import android.widget.VideoView

/**
 * A film, played by the phone itself. VideoView is the platform's own player:
 * no page, no embed, nothing borrowed from a browser.
 */
class FilmActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val slug = intent.getStringExtra(SLUG) ?: ""
        Films.bundled(this)
        val film = Films.find(slug)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0d0906"))
        }

        if (film == null) {
            root.addView(TextView(this).apply {
                text = "That film is not here."
                setTextColor(Color.parseColor("#e8e0d2"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setPadding(dp(24), dp(40), dp(24), 0)
            })
            setContentView(root)
            return
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        bar.addView(TextView(this).apply {
            text = "←"
            setTextColor(Color.parseColor("#e8e0d2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(0, 0, dp(14), 0)
            setOnClickListener { finish() }
        })
        bar.addView(TextView(this).apply {
            text = film.title
            setTextColor(Color.parseColor("#f2e7d4"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        root.addView(bar)

        val holder = FrameLayout(this)
        val video = VideoView(this)
        video.setVideoURI(Uri.parse(film.video))
        val controller = MediaController(this)
        controller.setAnchorView(video)
        video.setMediaController(controller)
        holder.addView(video, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
        root.addView(holder, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(TextView(this).apply {
            text = listOf(film.sub, film.length).filter { it.isNotEmpty() }.joinToString(" · ")
            setTextColor(Color.parseColor("#8f8375"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(16), dp(10), dp(16), dp(18))
        })

        setContentView(root)
        video.start()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val SLUG = "slug"
    }
}
