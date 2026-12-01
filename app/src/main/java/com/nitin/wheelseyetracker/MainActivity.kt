package com.nitin.wheelseyetracker

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.View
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
import android.content.Intent
import android.net.Uri

class MainActivity : Activity() {
    private lateinit var address: EditText
    private lateinit var web: WebView
    private val prefs by lazy { getSharedPreferences("tracker", MODE_PRIVATE) }
    private val defaultUrl = "https://wheelseye.com/ui/track"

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
            singleLine = true
            setText(prefs.getString("url", "") ?: "")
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
            text = "Your tracking link stays on this device. Sign-in or an authorized WheelsEye link may be required."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(2, 0, 2, 8)
        }
        root.addView(note)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return true
                    val host = uri.host ?: return true
                    if (uri.scheme == "https" && (host == "wheelseye.com" || host.endsWith(".wheelseye.com"))) {
                        return false
                    }
                    Toast.makeText(this@MainActivity, "External link blocked for safety", Toast.LENGTH_SHORT).show()
                    return true
                }
            }
        }
        root.addView(web, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        val saved = address.text.toString().trim()
        if (saved.isNotEmpty()) loadTracking()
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

    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
