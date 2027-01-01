package io.github.monkeyddavid09.trackit

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * TrackIt Android shell: serves the bundled web app from APK assets under a
 * private https origin (so localStorage persists per-app), fully offline.
 * No INTERNET permission is declared.
 */
class MainActivity : Activity() {

    private var webView: WebView? = null
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var pendingExportJson: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val wv = WebView(this)
        webView = wv
        wv.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        wv.setBackgroundColor(Color.parseColor("#0e0f13"))
        setContentView(wv)

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(false)
            builtInZoomControls = false
        }

        wv.addJavascriptInterface(Bridge(), "TrackItAndroid")
        wv.webViewClient = AssetClient()
        wv.webChromeClient = ChromeClient()

        if (savedInstanceState != null) {
            wv.restoreState(savedInstanceState)
        } else {
            wv.loadUrl(START_URL)
        }
    }

    /** Serves the bundled www assets for the private origin and blocks everything else. */
    private inner class AssetClient : WebViewClient() {
        override fun shouldInterceptRequest(
            view: WebView, request: WebResourceRequest
        ): WebResourceResponse {
            val uri = request.url
            if (uri.host != ORIGIN_HOST) {
                // Offline app: nothing external is ever loaded.
                return WebResourceResponse(
                    "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
                )
            }
            var path = uri.path
            if (path.isNullOrEmpty() || path == "/") path = "/index.html"
            // No directory traversal outside www/.
            val assetPath = "www" + path.replace("..", "")
            return try {
                val input = assets.open(assetPath)
                WebResourceResponse(mimeType(path), "utf-8", input)
            } catch (e: IOException) {
                WebResourceResponse(
                    "text/plain", "utf-8", 404, "Not Found",
                    null, ByteArrayInputStream(ByteArray(0))
                )
            }
        }

        override fun shouldOverrideUrlLoading(
            view: WebView, request: WebResourceRequest
        ): Boolean {
            // Keep navigation inside the bundled app.
            return request.url.host != ORIGIN_HOST
        }
    }

    private fun mimeType(path: String): String = when {
        path.endsWith(".html") -> "text/html"
        path.endsWith(".css") -> "text/css"
        path.endsWith(".js") -> "text/javascript"
        path.endsWith(".json") || path.endsWith(".webmanifest") -> "application/json"
        path.endsWith(".svg") -> "image/svg+xml"
        path.endsWith(".png") -> "image/png"
        else -> "application/octet-stream"
    }

    private inner class ChromeClient : WebChromeClient() {
        override fun onJsAlert(
            view: WebView, url: String, message: String, result: JsResult
        ): Boolean {
            AlertDialog.Builder(this@MainActivity)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }

        override fun onJsConfirm(
            view: WebView, url: String, message: String, result: JsResult
        ): Boolean {
            AlertDialog.Builder(this@MainActivity)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
                .setNegativeButton(android.R.string.cancel) { _, _ -> result.cancel() }
                .setOnCancelListener { result.cancel() }
                .show()
            return true
        }

        override fun onShowFileChooser(
            view: WebView,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams
        ): Boolean {
            fileChooserCallback?.onReceiveValue(null)
            fileChooserCallback = callback
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf("application/json", "text/plain", "*/*")
                )
            }
            return try {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQ_FILE_CHOOSER)
                true
            } catch (e: Exception) {
                fileChooserCallback = null
                false
            }
        }
    }

    /** Bridge used by app.js for backup export (blob downloads don't work in WebView). */
    inner class Bridge {
        @JavascriptInterface
        fun exportBackup(json: String, filename: String?) {
            runOnUiThread {
                pendingExportJson = json
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(
                        Intent.EXTRA_TITLE,
                        if (!filename.isNullOrEmpty()) filename else "trackit-backup.json"
                    )
                }
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(intent, REQ_EXPORT)
                } catch (e: Exception) {
                    pendingExportJson = null
                    Toast.makeText(
                        this@MainActivity,
                        "Could not open the file picker", Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_FILE_CHOOSER -> {
                val result =
                    if (resultCode == RESULT_OK && data?.data != null) {
                        arrayOf(data.data!!)
                    } else {
                        null
                    }
                fileChooserCallback?.onReceiveValue(result)
                fileChooserCallback = null
            }
            REQ_EXPORT -> {
                val uri = data?.data
                val json = pendingExportJson
                if (resultCode == RESULT_OK && uri != null && json != null) {
                    try {
                        val out = contentResolver.openOutputStream(uri)
                            ?: throw IOException("no stream")
                        out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        Toast.makeText(this, "Backup saved", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this, "Could not save backup", Toast.LENGTH_LONG).show()
                    }
                }
                pendingExportJson = null
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val wv = webView
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.saveState(outState)
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val ORIGIN_HOST = "trackit.local"
        private const val START_URL = "https://$ORIGIN_HOST/index.html"
        private const val REQ_FILE_CHOOSER = 1001
        private const val REQ_EXPORT = 1002
    }
}
