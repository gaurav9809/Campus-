package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import com.example.data.InstagramReelClient
import java.net.URI

private const val INSTAGRAM_HOME_URL = "https://www.instagram.com/reels/?theme=dark"

private fun isAllowedPersonalInstagramHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        scheme == "https" && (
            host == "instagram.com" ||
                host.endsWith(".instagram.com") ||
                host == "facebook.com" ||
                host.endsWith(".facebook.com") ||
                host == "meta.com" ||
                host.endsWith(".meta.com") ||
                host.endsWith(".cdninstagram.com") ||
                host.endsWith(".fbcdn.net")
            )
    } catch (_: Exception) {
        false
    }
}

/**
 * Device-local personal Instagram browser inside Loopin.
 * - Never reads, logs, intercepts, or uploads passwords, tokens, or cookies.
 * - No JavascriptInterface, no file/content access, HTTPS only, downloads blocked.
 * - Each user's session stays strictly sandboxed on their own device.
 * - Provides 1-tap sharing of the currently open Reel straight to Circle Reels.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PersonalInstagramBrowser(
    onShareReelUrl: (String) -> Unit,
    onOpenManualShare: () -> Unit,
    onOpenInstagramApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(INSTAGRAM_HOME_URL) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }

    val detectedReel = remember(currentUrl) {
        InstagramReelClient.extractReelUrlFromSharedText(currentUrl)
    }

    BackHandler(enabled = isFullScreen || canGoBack) {
        if (isFullScreen) {
            isFullScreen = false
        } else {
            webViewRef?.goBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // Slim OLED black private browser toolbar (hidden in Full Screen mode)
        if (!isFullScreen) {
            Surface(
                color = Color.Black,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { webViewRef?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("ig_browser_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Go back",
                                tint = if (canGoBack) Color.White else Color.White.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.loadUrl(INSTAGRAM_HOME_URL) },
                            modifier = Modifier.testTag("ig_browser_home_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = "Instagram Reels home",
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.reload() },
                            modifier = Modifier.testTag("ig_browser_reload_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reload Instagram",
                                tint = Color.White,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Private · Dark",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { isFullScreen = true },
                            modifier = Modifier.testTag("ig_browser_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Full screen",
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { showLogoutDialog = true },
                            modifier = Modifier.testTag("ig_browser_logout_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Log out and clear session",
                                tint = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        IconButton(
                            onClick = onOpenInstagramApp,
                            modifier = Modifier.testTag("ig_browser_open_app_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open Instagram app",
                                tint = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                    if (isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        setDownloadListener { _, _, _, _, _ ->
                            // Downloads stay disabled inside Loopin.
                        }
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            setSupportMultipleWindows(false)
                            javaScriptCanOpenWindowsAutomatically = false
                            builtInZoomControls = false
                            displayZoomControls = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                @Suppress("DEPRECATION")
                                forceDark = WebSettings.FORCE_DARK_ON
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                isLoading = newProgress < 100
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url?.toString()
                                if (isAllowedPersonalInstagramHost(target)) {
                                    return false
                                }
                                // Route non-Instagram links safely to the system browser
                                if (!target.isNullOrBlank() && target.startsWith("https://")) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                                isLoading = true
                            }

                            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                                isLoading = false
                                view?.evaluateJavascript(
                                    "try{document.documentElement.style.colorScheme='dark';document.documentElement.style.backgroundColor='#000';}catch(e){}",
                                    null,
                                )
                            }
                        }
                        loadUrl(INSTAGRAM_HOME_URL)
                        webViewRef = this
                    }
                },
            )

            // Floating exit button when in Full Screen mode
            if (isFullScreen) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    IconButton(
                        onClick = { isFullScreen = false },
                        modifier = Modifier.testTag("ig_browser_exit_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = "Exit full screen",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Floating 1-tap Share to Loopin button
            ExtendedFloatingActionButton(
                onClick = {
                    val freshUrl = webViewRef?.url ?: currentUrl
                    val reel = InstagramReelClient.extractReelUrlFromSharedText(freshUrl)
                    if (reel != null) {
                        onShareReelUrl(reel.canonicalUrl)
                    } else {
                        onOpenManualShare()
                    }
                },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = if (detectedReel != null) "Share Reel" else "Share Link",
                        fontWeight = FontWeight.Bold,
                    )
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = if (detectedReel != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f)
                },
                contentColor = if (detectedReel != null) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
                    .testTag("ig_browser_share_reel_fab"),
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log out of Instagram?") },
            text = {
                Text(
                    text = "This clears your personal Instagram cookies and login data stored on this device. Loopin never saves your password.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        CookieManager.getInstance().removeAllCookies {
                            CookieManager.getInstance().flush()
                        }
                        WebStorage.getInstance().deleteAllData()
                        webViewRef?.clearCache(true)
                        webViewRef?.clearHistory()
                        webViewRef?.loadUrl(INSTAGRAM_HOME_URL)
                    },
                    modifier = Modifier.testTag("confirm_ig_logout_button"),
                ) {
                    Text("Log out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
