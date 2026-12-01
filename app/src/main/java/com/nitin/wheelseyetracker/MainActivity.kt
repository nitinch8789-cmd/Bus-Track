package com.nitin.wheelseyetracker

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.ViewGroup
import android.view.Gravity
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
    private val prefs by lazy { getSharedPreferences("tracker", MODE_PRIVATE) }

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
            hint = "Paste WheelsEye tracking link"
            textSize = 14f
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
            setPadding(0, 10, 0, 10)
        }
        val track = Button(this).apply {
            text = "Track Vehicle"
            setOnClickListener { loadTracking() }
        }
        val refresh = Button(this).apply {
            text = "Refresh"
            setOnClickListener { if (::web.isInitialized) web.reload() }
        }
        actions.addView(track, LinearLayout.LayoutParams(0, 48, 1f))
        actions.addView(refresh, LinearLayout.LayoutParams(0, 48, 1f))
        root.addView(actions)

        val note = TextView(this).apply {
            text = "Official WheelsEye tracking page. Secure map and sign-in redirects are supported."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(2, 0, 2, 8)
        }
        root.addView(note)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return true
                    val scheme = uri.scheme?.lowercase() ?: return true
                    val host = uri.host?.lowercase().orEmpty()

                    // Keep browser-internal documents and app-generated content in WebView.
                    if (scheme in listOf("about", "data", "blob", "javascript")) return false

                    // HTTPS navigation is allowed for WheelsEye, maps, identity and CDN providers.
                    if (scheme == "https") return false

                    // Allow HTTP only for explicitly trusted WheelsEye/Google map domains.
                    val trustedHttp = listOf(
                        "wheelseye.com", "google.com", "google.co.in",
                        "googleapis.com", "gstatic.com", "googleusercontent.com"
                    ).any { host == it || host.endsWith(".$it") }
                    if (scheme == "http" && trustedHttp) return false

                    // Open supported external app links (telephone, mail, geo, intent) outside WebView.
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

                    Toast.makeText(this@MainActivity, "Blocked unsupported link type: $scheme", Toast.LENGTH_LONG).show()
                    return true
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
            return
        }
        prefs.edit().putString("url", link).apply()
        web.loadUrl(link)
    }

    @Deprecated("Deprecated in Android API; retained for compatibility")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
