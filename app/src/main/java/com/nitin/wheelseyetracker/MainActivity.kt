package com.nitin.wheelseyetracker

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.view.ViewGroup
import android.view.Gravity
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.net.Uri
import android.content.Intent

class MainActivity : Activity() {
    private lateinit var address: EditText
    private lateinit var web: WebView
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("tracker", MODE_PRIVATE) }
    private val refreshHandler = Handler(Looper.getMainLooper())
    private var pageLoaded = false
    private val autoRefreshIntervalMs = 30_000L
    private val autoRefresh = object : Runnable {
        override fun run() {
            if (!isFinishing && ::web.isInitialized && pageLoaded) {
                status.text = "Updating vehicle location automatically…"
                pageLoaded = false
                web.reload()
            }
            refreshHandler.postDelayed(this, autoRefreshIntervalMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(15, 23, 42)
        window.navigationBarColor = Color.BLACK

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 8)
            setBackgroundColor(Color.rgb(248, 250, 252))
        }
        val title = TextView(this).apply {
            text = "WheelsEye Tracker"
            textSize = 23f
            setTextColor(Color.rgb(15, 23, 42))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(2, 4, 2, 12)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        address = EditText(this).apply {
            hint = "WheelsEye tracking link"
            textSize = 13f
            setSingleLine(true)
            val savedUrl = prefs.getString("url", null)?.takeIf { it.isNotBlank() }
                ?: BuildConfig.DEFAULT_TRACKING_URL
            setText(savedUrl)
            if (savedUrl.isNotBlank()) prefs.edit().putString("url", savedUrl).apply()
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.WHITE)
        }
        root.addView(address, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 6)
        }
        val track = Button(this).apply {
            text = "Track Vehicle"
            setOnClickListener { loadTracking() }
        }
        val refresh = Button(this).apply {
            text = "Refresh"
            setOnClickListener {
                if (::web.isInitialized) {
                    status.text = "Refreshing tracking page…"
                    web.reload()
                }
            }
        }
        val browser = Button(this).apply {
            text = "Open Browser"
            setOnClickListener { openInBrowser() }
        }
        actions.addView(track, LinearLayout.LayoutParams(0, 48, 1f))
        actions.addView(refresh, LinearLayout.LayoutParams(0, 48, 1f))
        root.addView(actions)
        root.addView(browser, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        status = TextView(this).apply {
            text = "Ready to connect"
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(2, 4, 2, 8)
        }
        root.addView(status)

        web = WebView(this)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            userAgentString = userAgentString
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                status.text = if (newProgress < 100) "Loading WheelsEye… $newProgress%"
                    else "Page loaded. Waiting for live vehicle/map data…"
            }

            override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                android.util.Log.d("WheelsEyeWeb", "${message.message()} -- line ${message.lineNumber()}")
                return true
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "https" || scheme == "http" ||
                    scheme in listOf("about", "data", "blob", "javascript")) return false

                if (scheme == "intent") {
                    runCatching {
                        val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                        val fallback = intent.getStringExtra("browser_fallback_url")
                        if (!fallback.isNullOrBlank() && Uri.parse(fallback).scheme == "https") {
                            view?.loadUrl(fallback)
                        } else {
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                        }
                    }
                    return true
                }
                if (scheme in listOf("tel", "mailto", "geo")) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    return true
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                pageLoaded = false
                status.text = "Connecting to WheelsEye…"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                CookieManager.getInstance().flush()
                pageLoaded = true
                status.text = "Tracking page loaded • Auto-refresh every 60 seconds"
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    status.text = "Page load error: ${error?.description ?: "network error"}"
                }
            }

            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
                if (request?.isForMainFrame == true) {
                    status.text = "WheelsEye server error: HTTP ${response?.statusCode ?: "unknown"}"
                }
            }
        }

        root.addView(web, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        if (address.text.toString().trim().isNotEmpty()) loadTracking()
    }

    private fun loadTracking() {
        val link = address.text.toString().trim()
        val uri = runCatching { Uri.parse(link) }.getOrNull()
        val host = uri?.host ?: ""
        if (uri?.scheme != "https" || !(host == "wheelseye.com" || host.endsWith(".wheelseye.com")) ||
            !uri.path.orEmpty().startsWith("/ui/track")) {
            Toast.makeText(this, "Valid WheelsEye tracking link paste karein", Toast.LENGTH_LONG).show()
            status.text = "Please enter the official WheelsEye tracking link."
            return
        }
        prefs.edit().putString("url", link).apply()
        status.text = "Connecting to live tracking…"
        web.loadUrl(link)
    }

    private fun openInBrowser() {
        val link = address.text.toString().trim()
        if (link.startsWith("https://wheelseye.com/ui/track")) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                .onFailure { Toast.makeText(this, "Browser not available", Toast.LENGTH_LONG).show() }
        } else {
            Toast.makeText(this, "Enter a valid WheelsEye tracking link", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHandler.removeCallbacks(autoRefresh)
        if (::web.isInitialized) refreshHandler.postDelayed(autoRefresh, autoRefreshIntervalMs)
    }

    override fun onPause() {
        refreshHandler.removeCallbacks(autoRefresh)
        super.onPause()
    }

    @Deprecated("Deprecated in Android API; retained for compatibility")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        refreshHandler.removeCallbacks(autoRefresh)
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
