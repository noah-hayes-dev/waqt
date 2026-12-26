package dev.noah.waqt

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Two places, nothing else: the books, and the films.
 *
 * Both are the site itself, rendered here, so a book or a film added later
 * appears in the app without a new build. The time tool lives on the website.
 */
class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var message: TextView
    private lateinit var booksTab: TextView
    private lateinit var filmsTab: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF101218.toInt())
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(36, 30, 36, 6)
        }
        booksTab = tab("الكتب", BOOKS)
        filmsTab = tab("الأفلام", FILMS)
        bar.addView(booksTab)
        bar.addView(filmsTab)
        root.addView(
            bar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            setBackgroundColor(0xFF101218.toInt())
        }
        web.webViewClient = object : WebViewClient() {
            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) showWaiting()
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                response: android.webkit.WebResourceResponse
            ) {
                if (request.isForMainFrame) showWaiting()
            }
        }

        message = TextView(this).apply {
            text = "المكتبة والأفلام هيفتحوا أول ما الموقع يتحدّث.\n\nالموقع من دلوقتي على\nnoah-hayes-dev.github.io/waqt"
            textSize = 17f
            setTextColor(0xFFCFC8B8.toInt())
            setPadding(48, 72, 48, 48)
            visibility = View.GONE
        }

        val frame = FrameLayout(this)
        frame.addView(
            web,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        frame.addView(
            message,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(frame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        open(BOOKS)
    }

    private fun tab(label: String, url: String) = TextView(this).apply {
        text = label
        textSize = 18f
        setTextColor(0xFFCFC8B8.toInt())
        setPadding(0, 12, 52, 12)
        setOnClickListener { open(url) }
    }

    private fun open(url: String) {
        message.visibility = View.GONE
        web.visibility = View.VISIBLE
        booksTab.setTextColor(if (url == BOOKS) 0xFFF3EEE3.toInt() else 0xFF9C9484.toInt())
        filmsTab.setTextColor(if (url == FILMS) 0xFFF3EEE3.toInt() else 0xFF9C9484.toInt())
        web.loadUrl(url)
    }

    private fun showWaiting() {
        web.visibility = View.GONE
        message.visibility = View.VISIBLE
    }

    @Deprecated("One screen, two places: back goes back inside the page first.")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            web.loadUrl("about:blank")
            web.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val BOOKS = "https://noah-hayes-dev.github.io/waqt/library/"
        const val FILMS = "https://noah-hayes-dev.github.io/waqt/films/"
    }
}
