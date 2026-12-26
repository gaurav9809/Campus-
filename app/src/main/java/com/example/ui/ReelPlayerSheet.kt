package com.example.ui

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Makes Instagram's /embed/ Reel fill the entire Circle Reels viewport edge-to-edge on pure black,
 * stripping heavy backdrop blurs and white embed borders so Circle Reels feel native and smooth.
 */
internal const val FULLSCREEN_EMBED_REEL_JS =
    "try{" +
        "var de=document.documentElement;" +
        "if(de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "var id='loopin-embed-full-style';" +
        "var s=document.getElementById(id);" +
        "if(!s){s=document.createElement('style');s.id=id;(document.head||de).appendChild(s);}" +
        "s.textContent='" +
        "*{box-sizing:border-box!important;}" +
        "html,body{margin:0!important;padding:0!important;width:100vw!important;height:100vh!important;overflow:hidden!important;background:#000!important;transform:none!important;}" +
        "body *{visibility:hidden!important;pointer-events:none!important;transform:none!important;filter:none!important;perspective:none!important;box-shadow:none!important;border:0!important;background:transparent!important;}" +
        "iframe{visibility:visible!important;pointer-events:auto!important;position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;background:#000!important;z-index:2147483640!important;}" +
        "img.EmbeddedMediaImage{visibility:visible!important;position:fixed!important;top:0!important;left:0!important;right:0!important;bottom:0!important;width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;margin:0!important;padding:0!important;object-fit:contain!important;object-position:center center!important;background:#000!important;z-index:2147483642!important;}" +
        "video{visibility:visible!important;pointer-events:auto!important;position:fixed!important;top:0!important;left:0!important;right:0!important;bottom:0!important;width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;margin:0!important;padding:0!important;object-fit:contain!important;object-position:center center!important;background:transparent!important;z-index:2147483647!important;opacity:1!important;}" +
        "';" +
        "var alignNow=function(){" +
        "window.scrollTo(0,0);" +
        "var vs=document.querySelectorAll('video');" +
        "for(var i=0;i<vs.length;i++){" +
        "var v=vs[i];" +
        "v.playsInline=true;v.loop=true;" +
        "if(!v.dataset.loopinBound){" +
        "v.dataset.loopinBound='1';" +
        "v.addEventListener('click',function(ev){" +
        "ev.stopPropagation();" +
        "if(this.paused){this.dataset.loopinUserPaused='';var p=this.play();if(p&&p.catch)p.catch(function(){});}" +
        "else{this.dataset.loopinUserPaused='1';this.pause();}" +
        "});" +
        "}" +
        "if(v.paused&&!v.dataset.loopinUserPaused){var pr=v.play();if(pr&&pr.catch)pr.catch(function(){});}" +
        "}" +
        "};" +
        "alignNow();" +
        "setTimeout(alignNow,300);" +
        "setTimeout(alignNow,900);" +
        "setTimeout(alignNow,1800);" +
        "if(!window.__loopinAlignBound){window.__loopinAlignBound=true;window.addEventListener('resize',alignNow,{passive:true});}" +
        "}catch(e){}"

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
        parsed?.let { InstagramReelClient.buildSafeEmbedUrl(it) }
    }
    var isPageLoading by remember(embedUrl) { mutableStateOf(true) }
    var hasCommittedVisible by remember(embedUrl) { mutableStateOf(false) }
    var pageError by remember(embedUrl) { mutableStateOf<String?>(null) }
    var reloadKey by remember(embedUrl) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(embedUrl, reloadKey) {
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

    Box(modifier = modifier.background(Color.Black)) {
        key(embedUrl, reloadKey) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setLayerType(View.LAYER_TYPE_NONE, null)
                        overScrollMode = View.OVER_SCROLL_NEVER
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
                            cacheMode = WebSettings.LOAD_DEFAULT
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
                            userAgentString = buildMobileChromeUserAgent(userAgentString)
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

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                hasCommittedVisible = true
                                view?.evaluateJavascript(FULLSCREEN_EMBED_REEL_JS, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isPageLoading = false
                                hasCommittedVisible = true
                                view?.evaluateJavascript(FULLSCREEN_EMBED_REEL_JS, null)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    isPageLoading = false
                                    pageError = "Couldn't load this Reel. Check your connection and retry."
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                webViewRef = null
                                isPageLoading = false
                                pageError = "Reel player restarted. Tap Retry to play again."
                                return true
                            }
                        }
                        loadUrl(embedUrl)
                        webViewRef = this
                    }
                },
            )
        }

        if (isPageLoading && pageError == null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
            )
            if (!hasCommittedVisible) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Loading Reel…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (pageError != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = pageError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = {
                            pageError = null
                            isPageLoading = true
                            hasCommittedVisible = false
                            reloadKey++
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Retry", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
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
