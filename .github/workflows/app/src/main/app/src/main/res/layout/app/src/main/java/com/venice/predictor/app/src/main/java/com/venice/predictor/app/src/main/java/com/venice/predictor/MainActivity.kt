package com.venice.predictor

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.view.View
import android.webkit.*
import android.widget.*

class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var status: TextView
    private lateinit var hint: TextView
    private lateinit var panel: LinearLayout
    private lateinit var rec: TextView
    private lateinit var conf: TextView
    private lateinit var bar: ProgressBar

    private var loggedIn = false
    private var game = Game.APPLE
    private var inGame = false

    private val UA = "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        web = findViewById(R.id.web)
        status = findViewById(R.id.status)
        hint = findViewById(R.id.hint)
        panel = findViewById(R.id.panel)
        rec = findViewById(R.id.rec)
        conf = findViewById(R.id.conf)
        bar = findViewById(R.id.bar)

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = UA
        }
        web.addJavascriptInterface(Bridge(), Hook.BRIDGE)

        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) {
                super.onPageFinished(v, url)
                if (!loggedIn) {
                    if (url.contains("office/auth") || url.contains("login")) {
                        v.evaluateJavascript(Hook.AUTH_WATCH, null)
                    }
                } else if (inGame) {
                    v.evaluateJavascript("window.__GAME='" + game.id + "';", null)
                    v.evaluateJavascript(Hook.GAME_HOOK, null)
                } else {
                    v.evaluateJavascript(Hook.FIND_GAME, null)
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView, request: WebResourceRequest
            ): Boolean = false
        }

        findViewById<Button>(R.id.btnApple).setOnClickListener { pick(Game.APPLE) }
        findViewById<Button>(R.id.btnCrystal).setOnClickListener { pick(Game.CRYSTAL) }
        findViewById<Button>(R.id.btnReset).setOnClickListener {
            Predictor.reset()
            panel.visibility = View.GONE
            status.text = "تم التصفير"
        }

        web.loadUrl("https://1xbet.com/en/office/auth")
    }

    private fun pick(g: Game) {
        if (!loggedIn) {
            status.text = "سجل دخولك الأول"
            return
        }
        game = g
        inGame = false
        panel.visibility = View.GONE
        Predictor.reset()
        status.text = "افتح ${g.label} من الصفحة..."
        web.loadUrl("https://1xbet.com/allgamesentrance/")
    }

    private fun handle(type: String, data: String) {
        when (type) {
            "auth" -> {
                if (loggedIn) return
                loggedIn = true
                hint.visibility = View.GONE
                status.text = "تم الدخول — اختار اللعبة"
                web.loadUrl("https://1xbet.com/allgamesentrance/")
            }
            "url" -> {
                if (inGame || data.isBlank()) return
                inGame = true
                status.text = "جاري قراءة ${game.label}..."
                panel.visibility = View.VISIBLE
                web.loadUrl(data, mapOf("Referer" to "https://1xbet.com/"))
            }
            "round" -> {
                if (!inGame) return
                Predictor.feed(game, data)
                show()
            }
        }
    }

    private fun show() {
        val p = Predictor.next(game)
        rec.text = p.main
        conf.text = "الثقة: ${p.confidence}%  |  ${p.note}"
        bar.progress = p.confidence
    }

    inner class Bridge {
        @JavascriptInterface fun onEvent(type: String, data: String) {
            runOnUiThread { handle(type, data) }
        }
    }

    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
