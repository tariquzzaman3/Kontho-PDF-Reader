// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLDecoder
import java.util.Locale

/** A WebView that lets us read how far a chapter is scrolled, across or down. */
private class ReaderWebView(context: android.content.Context) : WebView(context) {
    fun verticalRange(): Int = computeVerticalScrollRange()
    fun horizontalRange(): Int = computeHorizontalScrollRange()
}

/**
 * Reads EPUB books. Chapters are shown in a locked-down WebView (no scripts, no network, no file access):
 * every file a chapter asks for is served straight out of the book. Can scroll down or turn pages
 * sideways, and can read the book aloud with the same voices as the PDF reader.
 */
class EpubReaderActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences(Ui.PREFS, MODE_PRIVATE) }
    private val palette by lazy { Ui.palette(this) }

    private var book: EpubBook? = null
    private var bookKey = ""
    private var bookName = ""
    private var bookUri: Uri? = null
    /** The chapter being read now (worked out from how far down the page you are). */
    private var chapter = 0
    private var sizes: List<Long> = emptyList()
    private var pageWindow: IntRange = 0..0
    private var continuous = true
    private var pendingRatio: Float? = null
    private var textZoom = 110
    private var horizontal = false

    private lateinit var root: FrameLayout
    private lateinit var web: ReaderWebView
    private lateinit var chrome: ReaderChrome
    private lateinit var loadingLabel: TextView
    private var insetTop = 0
    private var insetBottom = 0

    // --- read aloud
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var narrating = false
    private var narrationPaused = false
    private var narrationSegments: List<String> = emptyList()
    private var narrationIndex = 0
    private var narrationRun = 0
    private var narrateWhenLoaded = false
    private var narrationChapter = 0
    private var narrationNextChapter: Int? = null
    private var neuralActive = false

    private fun tr(en: String, bn: String): String = if (Ui.isBangla(this)) bn else en
    private fun dp(value: Int): Int = Ui.dp(this, value)
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.edgeToEdge(window)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val uri = intent.data ?: intent.getStringExtra(BookFormats.EXTRA_URI)?.let { Uri.parse(it) }
        bookName = intent.getStringExtra(BookFormats.EXTRA_NAME) ?: uri?.lastPathSegment ?: "Book"
        if (uri == null) {
            finish()
            return
        }
        bookUri = uri
        bookKey = BookFormats.key(uri)
        textZoom = prefs.getInt("epub_zoom", 110)
        continuous = prefs.getBoolean("epub_continuous", true)
        horizontal = (prefs.getString("epub_direction_$bookKey", null)
            ?: prefs.getString("epub_direction", "vertical")) == "horizontal"

        root = FrameLayout(this)
        setContentView(root)
        applyThemeColors()
        loadingLabel = Ui.text(this, tr("Opening…", "খোলা হচ্ছে…"), 16f, ReaderTheme.textColors(this).text)
            .apply { gravity = Gravity.CENTER }
        root.addView(loadingLabel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            insetTop = bars.top
            insetBottom = bars.bottom
            applyInsets()
            insets
        }
        ViewCompat.requestApplyInsets(root)

        Thread({
            try {
                val file: File = ArchiveCache.fileFor(this, uri, "epub") { percent ->
                    runOnUiThread { loadingLabel.text = tr("Opening… $percent%", "খোলা হচ্ছে… $percent%") }
                }
                val opened = EpubBook.open(file)
                runOnUiThread {
                    if (isFinishing || isDestroyed) opened.close() else onBookReady(opened)
                }
            } catch (error: Throwable) {
                runOnUiThread { fail(error.message ?: tr("Could not open this book.", "এই বইটি খোলা যায়নি।")) }
            }
        }, "kontho-epub-open").apply { isDaemon = true }.start()
    }

    private fun fail(message: String) {
        if (isFinishing || isDestroyed) return
        KDialog(this)
            .setTitle(tr("Could not open book", "বই খোলা যায়নি"))
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton(tr("Close", "বন্ধ")) { _, _ -> finish() }
            .show()
    }

    private fun applyThemeColors() {
        val c = ReaderTheme.textColors(this)
        root.setBackgroundColor(c.background)
        Ui.applySystemBars(window, Palette(c.dark), c.background)
        window.statusBarColor = c.background
        if (::web.isInitialized) web.setBackgroundColor(c.background)
    }

    // ---------------------------------------------------------------- book

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun onBookReady(opened: EpubBook) {
        book = opened
        root.removeView(loadingLabel)

        web = ReaderWebView(this).apply {
            setBackgroundColor(ReaderTheme.textColors(this@EpubReaderActivity).background)
            settings.apply {
                // Books never get scripts, network or file access, whatever they ask for.
                javaScriptEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                setGeolocationEnabled(false)
                blockNetworkLoads = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                textZoom = this@EpubReaderActivity.textZoom
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            webViewClient = readerClient()
        }
        val taps = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (!horizontal) {
                    val type = web.hitTestResult.type
                    if (type == WebView.HitTestResult.SRC_ANCHOR_TYPE || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                        return false
                    }
                }
                onTapAt(e.x, e.y)
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (!horizontal) return false
                if (kotlin.math.abs(vx) > kotlin.math.abs(vy)) turn(if (vx < 0) 1 else -1)
                return true
            }
        })
        web.setOnTouchListener { _, event ->
            taps.onTouchEvent(event)
            // Sideways paging handles its own swipes; scrolling down uses the WebView's own.
            horizontal
        }
        root.addView(web, 0, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        buildChrome()
        applyInsets()

        sizes = opened.spine.map { opened.sizeOf(it) }
        val saved = prefs.getString("epub_pos_$bookKey", null)
        var startChapter = 0
        var ratio: Float? = null
        saved?.split(':')?.let { parts ->
            startChapter = parts.getOrNull(0)?.toIntOrNull() ?: 0
            ratio = parts.getOrNull(1)?.toFloatOrNull()
        }
        openWindow(startChapter.coerceIn(0, opened.spine.size - 1), ratio, null)
        chrome.show()
    }

    private fun windowUrl(range: IntRange) = "https://$HOST/$WINDOW_PREFIX${range.first}-${range.last}.html"

    /**
     * Shows the chapters from [start] on as one continuous page (or just that chapter when continuous scrolling is
     * off). [ratio] is a position down the page to return to; [fragment] is an anchor to jump to.
     */
    private fun openWindow(start: Int, ratio: Float?, fragment: String?) {
        val opened = book ?: return
        pageWindow = EpubWindow.range(sizes, start.coerceIn(0, opened.spine.size - 1), continuous)
        loadWindow(ratio, fragment)
    }

    /** Shows the chapters that end at [end]; used when scrolling back above the first chapter on the page. */
    private fun openWindowEndingAt(end: Int) {
        pageWindow = EpubWindow.rangeEndingAt(sizes, end, continuous)
        loadWindow(null, "kontho-end")
    }

    private fun loadWindow(ratio: Float?, fragment: String?) {
        pendingRatio = ratio
        chapter = EpubWindow.chapterAt(sizes, pageWindow, ratio ?: 0f)
        web.loadUrl(windowUrl(pageWindow) + if (fragment != null && ratio == null) "#$fragment" else "")
    }

    /** Goes to a chapter: a jump inside the page when it is already there, otherwise a new pageWindow starts at it. */
    private fun goToChapter(index: Int, fragment: String? = null) {
        val opened = book ?: return
        val target = index.coerceIn(0, opened.spine.size - 1)
        if (target in pageWindow) {
            chapter = target
            web.loadUrl(windowUrl(pageWindow) + "#" + (fragment ?: EpubWindow.chapterAnchor(target)))
        } else {
            openWindow(target, null, fragment ?: EpubWindow.chapterAnchor(target))
        }
    }

    private fun readerClient() = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val url = request.url
            if (url.host != HOST) return blocked()
            val path = try {
                URLDecoder.decode((url.encodedPath ?: "").removePrefix("/").replace("+", "%2B"), "UTF-8")
            } catch (_: Exception) {
                return blocked()
            }
            val opened = book ?: return blocked()
            if (path.startsWith(WINDOW_PREFIX)) {
                val numbers = path.removePrefix(WINDOW_PREFIX).removeSuffix(".html").split('-')
                val first = numbers.getOrNull(0)?.toIntOrNull() ?: return blocked()
                val last = numbers.getOrNull(1)?.toIntOrNull() ?: return blocked()
                if (first < 0 || last < first || last >= opened.spine.size) return blocked()
                val chapters = (first..last).mapNotNull { index ->
                    val chapterPath = opened.spine[index]
                    opened.read(chapterPath)?.let { EpubWindow.Chapter(index, chapterPath, String(it, Charsets.UTF_8)) }
                }
                val combined = EpubWindow.combine(chapters, opened.spine, HOST, windowUrl(first..last))
                return WebResourceResponse("text/html", "UTF-8", ByteArrayInputStream(styled(combined.toByteArray(Charsets.UTF_8))))
            }
            val bytes = opened.read(path) ?: return WebResourceResponse(
                "text/plain", "UTF-8", 404, "Not found", emptyMap(), ByteArrayInputStream(ByteArray(0))
            )
            val mime = opened.mimeOf(path)
            return WebResourceResponse(mime, null, ByteArrayInputStream(bytes))
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url
            if (url.host == HOST) {
                val path = URLDecoder.decode((url.encodedPath ?: "").removePrefix("/").replace("+", "%2B"), "UTF-8")
                // A jump inside the page being shown: let the page scroll to it.
                if (path.startsWith(WINDOW_PREFIX)) return false
                val index = book?.spine?.indexOf(path) ?: -1
                if (index >= 0) {
                    goToChapter(index, url.fragment)
                    return true
                }
                return false
            }
            if (url.scheme == "http" || url.scheme == "https") {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE))
                } catch (_: Exception) {
                }
            }
            return true
        }

        override fun onPageFinished(view: WebView, url: String?) {
            val ratio = pendingRatio
            pendingRatio = null
            view.postDelayed({
                if (ratio != null) scrollToRatio(ratio)
                if (narrateWhenLoaded) {
                    narrateWhenLoaded = false
                    startNarration(fromStart = true, chapterOverride = narrationNextChapter)
                }
            }, 180)
        }
    }

    private fun blocked() = WebResourceResponse(
        "text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0))
    )

    /** Puts the reader's colours (and sideways pages, when chosen) into a chapter with one style block. */
    private fun styled(bytes: ByteArray): ByteArray {
        val c = ReaderTheme.textColors(this)
        fun hex(color: Int) = String.format("#%06X", color and 0xFFFFFF)
        val sectionCss = if (horizontal) {
            "section[data-ch]+section[data-ch]{break-before:column!important;}"
        } else {
            "section[data-ch]+section[data-ch]{margin-top:2.2em!important;padding-top:1.4em!important;" +
                "border-top:1px solid rgba(128,128,128,0.35)!important;}"
        }
        val layout = sectionCss + if (horizontal) {
            "html{overflow:hidden!important;height:100%!important;}" +
                "body{height:100vh!important;box-sizing:border-box!important;margin:0!important;" +
                "padding:18px 20px!important;column-width:calc(100vw - 40px)!important;column-gap:40px!important;" +
                "column-fill:auto!important;overflow:visible!important;}"
        } else {
            "body{margin:0!important;padding:14px 20px 28px!important;}"
        }
        val css = "<style>html,body{background:${hex(c.background)}!important;color:${hex(c.text)}!important;}" +
            "body{line-height:1.6;-webkit-text-size-adjust:100%;overflow-wrap:anywhere;}" + layout +
            "body *{color:inherit!important;background-color:transparent!important;}" +
            "a,a *{color:${hex(c.link)}!important;}img{max-width:100%!important;max-height:90vh!important;height:auto!important;}</style>"
        val html = String(bytes, Charsets.UTF_8)
        val at = html.indexOf("</head>", ignoreCase = true)
        val out = if (at >= 0) html.substring(0, at) + css + html.substring(at) else css + html
        return out.toByteArray(Charsets.UTF_8)
    }

    // ---------------------------------------------------------------- scrolling and page turns

    private fun position(): Float {
        return if (horizontal) {
            val range = (web.horizontalRange() - web.width).coerceAtLeast(1)
            (web.scrollX.toFloat() / range).coerceIn(0f, 1f)
        } else {
            val range = (web.verticalRange() - web.height).coerceAtLeast(1)
            (web.scrollY.toFloat() / range).coerceIn(0f, 1f)
        }
    }

    private fun scrollToRatio(ratio: Float) {
        if (horizontal) {
            val range = (web.horizontalRange() - web.width).coerceAtLeast(0)
            val pages = if (web.width > 0) Math.round(range * ratio / web.width.toFloat()) else 0
            web.scrollTo((pages * web.width).coerceAtMost(range), 0)
        } else {
            val range = (web.verticalRange() - web.height).coerceAtLeast(0)
            web.scrollTo(0, (range * ratio).toInt())
        }
    }

    private fun onTapAt(x: Float, y: Float) {
        if (horizontal) {
            val w = web.width
            when {
                x < w / 3f -> turn(-1)
                x > w * 2f / 3f -> turn(1)
                else -> chrome.toggle()
            }
        } else {
            val h = web.height
            when {
                y < h / 3f -> turn(-1)
                y > h * 2f / 3f -> turn(1)
                else -> chrome.toggle()
            }
        }
    }

    /** Next (1) or previous (-1) page; past the end of a chapter it goes on to the next chapter. */
    private fun turn(direction: Int) {
        val opened = book ?: return
        chrome.hide()
        if (horizontal) {
            val range = (web.horizontalRange() - web.width).coerceAtLeast(0)
            val target = web.scrollX + direction * web.width
            when {
                target < 0 && web.scrollX <= 0 -> previousWindow()
                target > range && web.scrollX >= range - 2 -> nextWindow()
                else -> web.scrollTo(target.coerceIn(0, range), 0)
            }
        } else {
            val range = (web.verticalRange() - web.height).coerceAtLeast(0)
            val step = (web.height * 0.88f).toInt()
            val target = web.scrollY + direction * step
            when {
                direction < 0 && web.scrollY <= 0 -> previousWindow()
                direction > 0 && web.scrollY >= range - 2 -> nextWindow()
                else -> web.scrollTo(0, target.coerceIn(0, range))
            }
        }
    }

    /** The chapter on screen now, judged from how far down the page you are. */
    private fun currentChapter(): Int {
        if (book == null || !::web.isInitialized) return chapter
        chapter = EpubWindow.chapterAt(sizes, pageWindow, position())
        return chapter
    }

    private fun toggleContinuous() {
        val here = currentChapter()
        continuous = !continuous
        prefs.edit().putBoolean("epub_continuous", continuous).apply()
        toast(
            if (continuous) tr("Continuous scrolling is on: chapters flow into each other.", "নিরবচ্ছিন্ন স্ক্রল চালু: অধ্যায়গুলো একটার পর একটা চলবে।")
            else tr("Continuous scrolling is off: one chapter at a time.", "নিরবচ্ছিন্ন স্ক্রল বন্ধ: একবারে একটি অধ্যায়।")
        )
        openWindow(here, null, EpubWindow.chapterAnchor(here))
    }

    /** Past the last chapter on the page: carry on with the next ones. */
    private fun nextWindow() {
        val opened = book ?: return
        if (pageWindow.last < opened.spine.size - 1) openWindow(pageWindow.last + 1, null, null)
    }

    /** Above the first chapter on the page: bring in the ones before it. */
    private fun previousWindow() {
        if (pageWindow.first > 0) openWindowEndingAt(pageWindow.first - 1)
    }

    // ---------------------------------------------------------------- chrome

    private fun buildChrome() {
        val actions = LinkedHashMap<ReaderAction, () -> Unit>()
        actions[ReaderAction.READ_ALOUD] = { toggleNarration() }
        actions[ReaderAction.ROTATE] = { rotate() }
        actions[ReaderAction.SHARE] = { bookUri?.let { BookSharing.share(this, it, bookName) } }
        actions[ReaderAction.DOWNLOAD] = { bookUri?.let { BookSharing.download(this, it, bookName) } }
        actions[ReaderAction.CONTENTS] = { showContents() }
        actions[ReaderAction.TEXT_SIZE] = { showTextDialog() }
        actions[ReaderAction.THEME] = { showTheme() }
        actions[ReaderAction.DIRECTION] = { showDirectionDialog() }
        chrome = ReaderChrome(
            this, root, BookKind.EPUB, book?.title ?: BookFormats.title(bookName),
            ReaderChrome.Handlers(
                onBack = { finish() },
                onMenu = { showMenu() },
                onContents = { showContents() },
                onTextSize = { showTextDialog() },
                onTheme = { showTheme() },
                actions = actions,
                isActive = { it == ReaderAction.READ_ALOUD && narrating && !narrationPaused }
            )
        )
        updateChapterLabel()
    }

    private fun applyInsets() {
        if (!::root.isInitialized) return
        if (::web.isInitialized) {
            (web.layoutParams as? FrameLayout.LayoutParams)?.let {
                it.topMargin = insetTop
                it.bottomMargin = insetBottom
                web.layoutParams = it
            }
        }
        if (::chrome.isInitialized) chrome.setInsets(insetTop, insetBottom)
    }

    private fun updateChapterLabel() {
        // Chapter position is shown in the contents list; nothing else to refresh on the controls.
    }

    private fun rotate() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }

    private fun showTheme() {
        chrome.pauseHide()
        ReaderChrome.showThemeDialog(this) {
            applyThemeColors()
            reloadHere()
            chrome.keepVisible()
        }
    }

    private fun reloadHere() {
        if (book == null) return
        openWindow(pageWindow.first, position(), null)
    }

    private fun showMenu() {
        chrome.pauseHide()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += tr("Scroll direction…", "স্ক্রলের দিক…") to { showDirectionDialog() }
        items += tr("Reading colours…", "পড়ার রং…") to { showTheme() }
        items += (if (continuous) tr("Continuous scrolling: On", "নিরবচ্ছিন্ন স্ক্রল: চালু")
            else tr("Continuous scrolling: Off", "নিরবচ্ছিন্ন স্ক্রল: বন্ধ")) to { toggleContinuous() }
        items += tr("Text size…", "লেখার আকার…") to { showTextDialog() }
        items += tr("Contents", "সূচিপত্র") to { showContents() }
        items += (if (narrating) tr("Stop reading aloud", "পড়া বন্ধ করুন") else tr("Read aloud", "পড়ে শোনান")) to {
            if (narrating) stopNarration() else startNarration(fromStart = false)
        }
        items += tr("Rotate screen", "স্ক্রিন ঘোরান") to { rotate() }
        items += tr("Share", "শেয়ার") to { bookUri?.let { BookSharing.share(this, it, bookName) } }
        items += tr("Download", "ডাউনলোড") to { bookUri?.let { BookSharing.download(this, it, bookName) } }
        items += tr("Safe reading (scripts and internet off)", "নিরাপদ পড়া (স্ক্রিপ্ট ও ইন্টারনেট বন্ধ)") to { showSafetyNote() }
        ReaderChrome.showMenu(this, tr("Menu", "মেনু"), items) { chrome.keepVisible() }
    }

    private fun showSafetyNote() {
        KDialog(this)
            .setTitle(tr("Safe reading", "নিরাপদ পড়া"))
            .setMessage(
                tr(
                    "Books are shown with scripts and internet access switched off, and they cannot reach other files on your phone. Links to websites open in your browser only when you tap them. This protection is always on.",
                    "বই দেখানোর সময় স্ক্রিপ্ট ও ইন্টারনেট বন্ধ থাকে, আর বই আপনার ফোনের অন্য ফাইল দেখতে পারে না। ওয়েবসাইটের লিংকে ট্যাপ করলে তবেই ব্রাউজারে খোলে। এই সুরক্ষা সবসময় চালু থাকে।"
                )
            )
            .setPositiveButton(tr("OK", "ঠিক আছে")) { _, _ -> chrome.keepVisible() }
            .show()
    }

    private fun showDirectionDialog() {
        chrome.pauseHide()
        val labels = arrayOf(
            tr("Top to bottom (scroll)", "উপর থেকে নিচে (স্ক্রল)"),
            tr("Left to right (pages)", "বাম থেকে ডানে (পৃষ্ঠা)")
        )
        KDialog(this)
            .setTitle(tr("Scroll direction", "স্ক্রলের দিক"))
            .setSingleChoiceItems(labels, if (horizontal) 1 else 0) { _, which ->
                val wantHorizontal = which == 1
                prefs.edit().putString("epub_direction_$bookKey", if (wantHorizontal) "horizontal" else "vertical")
                    .putString("epub_direction", if (wantHorizontal) "horizontal" else "vertical").apply()
                if (wantHorizontal != horizontal) {
                    val ratio = position()
                    horizontal = wantHorizontal
                    openWindow(pageWindow.first, ratio, null)
                }
                chrome.keepVisible()
            }
            .setNegativeButton(tr("Close", "বন্ধ")) { _, _ -> chrome.keepVisible() }
            .show()
    }

    private fun showContents() {
        val opened = book ?: return
        chrome.pauseHide()
        val entries = opened.toc
        if (entries.isEmpty()) {
            val titles = opened.spine.mapIndexed { i, _ -> tr("Section ${i + 1}", "অংশ ${i + 1}") }.toTypedArray()
            KDialog(this)
                .setTitle(tr("Contents", "সূচিপত্র"))
                .setSingleChoiceItems(titles, currentChapter()) { _, which -> goToChapter(which) }
                .setNegativeButton(tr("Close", "বন্ধ")) { _, _ -> chrome.keepVisible() }
                .show()
            return
        }
        val here = currentChapter()
        val current = entries.indexOfLast { opened.spine.indexOf(it.path) in 0..here }.coerceAtLeast(0)
        KDialog(this)
            .setTitle(tr("Contents", "সূচিপত্র"))
            .setSingleChoiceItems(entries.map { it.title }.toTypedArray(), current) { _, which ->
                val entry = entries[which]
                val index = opened.spine.indexOf(entry.path)
                if (index >= 0) goToChapter(index, entry.fragment)
            }
            .setNegativeButton(tr("Close", "বন্ধ")) { _, _ -> chrome.keepVisible() }
            .show()
    }

    private fun showTextDialog() {
        chrome.pauseHide()
        val editor = ReaderControls.percentEditor(
            this, palette, tr("Text size", "লেখার আকার"), 50, 300, 10, textZoom
        ) { percent ->
            if (percent != textZoom) {
                textZoom = percent
                prefs.edit().putInt("epub_zoom", textZoom).apply()
                web.settings.textZoom = textZoom
                // Sideways pages must be laid out again for the new size, keeping the place.
                if (horizontal) reloadHere()
            }
        }
        KDialog(this)
            .setTitle(tr("Text size", "লেখার আকার"))
            .setMessage(tr("Drag the slider, tap − or +, or type a number.", "স্লাইডার টানুন, − বা + চাপুন, অথবা সংখ্যা লিখুন।"))
            .setView(editor)
            .setPositiveButton(tr("Done", "শেষ")) { _, _ -> chrome.keepVisible() }
            .setOnCancelListener { chrome.keepVisible() }
            .show()
    }

    // ---------------------------------------------------------------- read aloud

    private fun toggleNarration() {
        when {
            narrating && !narrationPaused -> pauseNarration()
            narrating && narrationPaused -> resumeNarration()
            else -> startNarration(fromStart = false)
        }
        chrome.refresh()
    }

    private fun ensureSpeech(): Boolean {
        if (tts == null) {
            tts = TextToSpeech(this) { status -> ttsReady = status == TextToSpeech.SUCCESS }
            toast(tr("Speech engine is starting. Tap read aloud again in a moment.", "স্পিচ ইঞ্জিন চালু হচ্ছে। একটু পরে আবার ট্যাপ করুন।"))
            return false
        }
        if (!ttsReady) {
            toast(tr("Speech engine is still starting.", "স্পিচ ইঞ্জিন এখনও চালু হচ্ছে।"))
            return false
        }
        return true
    }

    /** Reads the current chapter, starting near where you are in it (or from its top). */
    private fun startNarration(fromStart: Boolean, chapterOverride: Int? = null) {
        val opened = book ?: return
        val reading = (chapterOverride ?: currentChapter()).coerceIn(0, opened.spine.size - 1)
        narrationChapter = reading
        val html = opened.read(opened.spine[reading])?.let { String(it, Charsets.UTF_8) }.orEmpty()
        val segments = EpubText.paragraphs(html)
        if (segments.isEmpty()) {
            // Picture-only chapter: move on while reading, otherwise say so.
            if (narrating && reading < opened.spine.size - 1) {
                narrating = true
                continueWithChapter(reading + 1)
            } else {
                narrating = false
                toast(tr("There is no text to read in this chapter.", "এই অধ্যায়ে পড়ার মতো লেখা নেই।"))
            }
            return
        }
        val text = segments.joinToString(" ")
        val engine = VoiceEngines.selected(this)
        neuralActive = engine != VoiceEngines.SYSTEM && VoiceEngines.hasBangla(text) && VoiceEngines.isReady(this, engine)
        if (!neuralActive && !ensureSpeech()) return
        narrationSegments = segments
        // Start near where you are: how far down this chapter the screen is, judged from the chapter's share of the page.
        val chapterStart = EpubWindow.startRatio(sizes, pageWindow, reading)
        val chapterShare = (EpubWindow.startRatio(sizes, pageWindow, reading + 1) - chapterStart).coerceAtLeast(0.0001f)
        val within = ((position() - chapterStart) / chapterShare).coerceIn(0f, 1f)
        narrationIndex = if (fromStart || chapterOverride != null || reading !in pageWindow) 0
            else (within * segments.size).toInt().coerceIn(0, segments.size - 1)
        narrating = true
        narrationPaused = false
        speakFrom(narrationIndex)
        chrome.refresh()
    }

    private fun speakFrom(start: Int) {
        val segments = narrationSegments
        if (start !in segments.indices) return
        val run = ++narrationRun
        val rate = prefs.getFloat("narration_rate", 0.85f).coerceIn(0.5f, 1.5f)
        if (neuralActive) {
            val speaker = VoiceRuntime.speaker(this, VoiceEngines.selected(this))
            if (speaker == null) {
                narrating = false
                return
            }
            speaker.speak(segments, start, rate, object : SegmentSpeaker.Callback {
                override fun onSegmentStarted(index: Int) {
                    if (run == narrationRun) narrationIndex = index
                }

                override fun onFinished() {
                    if (run == narrationRun) onChapterNarrated()
                }

                override fun onError(message: String) {
                    if (run != narrationRun) return
                    // Fall back to the device voice from the same paragraph.
                    neuralActive = false
                    if (ensureSpeech()) speakFrom(narrationIndex) else stopNarration()
                }

                override fun onInterrupted() {
                    if (run == narrationRun) pauseNarration()
                }
            })
            return
        }
        val speech = tts ?: return
        val text = segments.joinToString(" ")
        val locale = when {
            VoiceEngines.hasBangla(text) -> Locale("bn", "BD")
            text.any { it in '\u0600'..'\u06FF' } -> Locale("ar")
            else -> Locale.getDefault()
        }
        speech.setLanguage(locale)
        speech.setSpeechRate(rate)
        speech.setPitch(prefs.getFloat("narration_pitch", 1.0f).coerceIn(0.5f, 1.5f))
        speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val parts = utteranceId?.split('-') ?: return
                if (parts.size == 3 && parts[0] == "epub" && parts[1].toIntOrNull() == run) {
                    parts[2].toIntOrNull()?.let { narrationIndex = it }
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == "epub-$run-${segments.lastIndex}") runOnUiThread { if (run == narrationRun) onChapterNarrated() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {}
        })
        for (index in start until segments.size) {
            speech.speak(
                segments[index],
                if (index == start) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                "epub-$run-$index"
            )
        }
    }

    private fun onChapterNarrated() {
        val opened = book ?: return
        if (narrating && !narrationPaused && narrationChapter < opened.spine.size - 1) {
            continueWithChapter(narrationChapter + 1)
        } else {
            narrating = false
            chrome.refresh()
        }
    }

    /** Moves the page to the next chapter and keeps reading aloud from its start. */
    private fun continueWithChapter(next: Int) {
        if (next in pageWindow) {
            chapter = next
            web.loadUrl(windowUrl(pageWindow) + "#" + EpubWindow.chapterAnchor(next))
            startNarration(fromStart = true, chapterOverride = next)
        } else {
            narrationNextChapter = next
            narrateWhenLoaded = true
            openWindow(next, null, EpubWindow.chapterAnchor(next))
        }
    }

    private fun silence() {
        narrationRun++
        VoiceRuntime.stopAll()
        tts?.stop()
    }

    private fun pauseNarration() {
        if (!narrating) return
        narrationPaused = true
        silence()
        chrome.refresh()
    }

    private fun resumeNarration() {
        narrationPaused = false
        speakFrom(narrationIndex)
        chrome.refresh()
    }

    private fun stopNarration() {
        narrating = false
        narrationPaused = false
        narrateWhenLoaded = false
        silence()
        if (::chrome.isInitialized) chrome.refresh()
    }

    // ---------------------------------------------------------------- lifecycle

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (book != null && ::web.isInitialized) web.postDelayed({ reloadHere() }, 200)
    }

    override fun onPause() {
        super.onPause()
        if (book != null && ::web.isInitialized) {
            prefs.edit().putString("epub_pos_$bookKey", "${pageWindow.first}:${position()}").apply()
        }
        if (narrating && !narrationPaused) pauseNarration()
    }

    override fun onDestroy() {
        stopNarration()
        tts?.shutdown()
        tts = null
        if (::chrome.isInitialized) chrome.destroy()
        if (::web.isInitialized) {
            root.removeView(web)
            web.destroy()
        }
        try {
            book?.close()
        } catch (_: Exception) {
        }
        book = null
        super.onDestroy()
    }

    companion object {
        private const val HOST = "kontho-epub.local"
        private const val WINDOW_PREFIX = "__book__/"
    }
}
