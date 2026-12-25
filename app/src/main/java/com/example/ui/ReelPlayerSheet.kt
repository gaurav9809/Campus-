package com.example.ui

import android.annotation.SuppressLint
import android.os.Build
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.core.findActivity
import com.example.data.InstagramReelClient
import com.example.data.SharedReel

/**
 * Sets FLAG_SECURE on the hosting Activity (and Dialog window if inside one) while composed,
 * blocking screenshots and screen recording while viewing private circle reels.
 */
@Composable
fun ReelWindowProtectionEffect() {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(context, view) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val activityWindow = context.findActivity()?.window
        val hadDialogFlag = dialogWindow?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
        val hadActivityFlag = activityWindow?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0

        dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        onDispose {
            if (!hadDialogFlag) dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (!hadActivityFlag) activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/**
 * Reusable hardened view-only Instagram Reel WebView:
 * - Strictly restricted to HTTPS Instagram embed/CDN hosts
 * - Downloads blocked (DownloadListener no-op)
 * - Long-press save/copy context menu disabled
 * - No file:// or content:// access, no JS bridges, no popups
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ViewOnlyReelWebView(
    reelUrl: String,
    modifier: Modifier = Modifier,
) {
    val parsed = remember(reelUrl) { InstagramReelClient.parseAndValidateReelUrl(reelUrl) }
    val embedUrl = remember(parsed) {
        parsed?.let { "${InstagramReelClient.buildSafeEmbedUrl(it)}?theme=dark" }
    }
    var isPageLoading by remember(embedUrl) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(embedUrl) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    if (embedUrl == null) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Invalid Instagram Reel link.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    isLongClickable = false
                    isHapticFeedbackEnabled = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setOnLongClickListener { true }
                    setDownloadListener { _, _, _, _, _ ->
                        // View-only mode: downloads are intentionally disabled.
                    }
                    settings.apply {
                        javaScriptEnabled = true // Needed for Instagram's public embed player
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        setSupportMultipleWindows(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            @Suppress("DEPRECATION")
                            forceDark = WebSettings.FORCE_DARK_ON
                        }
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            // Never leave the app or navigate off Instagram's HTTPS embed hosts.
                            val target = request?.url?.toString()
                            if (!InstagramReelClient.isAllowedWebViewUrl(target)) return true
                            // Block navigating to raw download endpoints or external login pages outside /embed/
                            val lower = target.orEmpty().lowercase()
                            if (lower.contains("/accounts/login") || lower.contains("dl=1")) return true
                            return false
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isPageLoading = false
                            view?.evaluateJavascript(
                                "try{document.documentElement.style.colorScheme='dark';document.documentElement.style.backgroundColor='#000';document.body.style.backgroundColor='#000';}catch(e){}",
                                null,
                            )
                        }
                    }
                    loadUrl(embedUrl)
                    webViewRef = this
                }
            },
            update = { view ->
                if (view.url != embedUrl && isPageLoading) {
                    view.loadUrl(embedUrl)
                }
            },
        )

        if (isPageLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
            )
        }
    }
}

/**
 * Full-screen view-only Reel dialog (used when tapping a Reel link inside encrypted group chat).
 */
@Composable
fun ReelPlayerDialog(
    reel: SharedReel,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ReelWindowProtectionEffect()

        Surface(
            color = Color.Black,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                ViewOnlyReelWebView(
                    reelUrl = reel.reelUrl,
                    modifier = Modifier.fillMaxSize(),
                )

                // Overlaid top bar with soft dark scrim
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_reel_player_button"),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Close reel player",
                                tint = Color.White,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = reel.title.ifBlank { "Instagram Reel" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "View-only · No downloads",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                }

                if (!reel.captionNote.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                )
                            )
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(16.dp)
                            .align(Alignment.BottomCenter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Text(
                            text = "${reel.sharedByName}:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = reel.captionNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
