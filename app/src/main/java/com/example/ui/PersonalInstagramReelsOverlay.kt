package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.net.URI

internal const val INSTAGRAM_HOME_URL = "https://www.instagram.com/"
internal const val INSTAGRAM_REELS_URL = "https://www.instagram.com/reels/"

/**
 * Pure read-only DOM check: never reads cookies, localStorage tokens, or passwords.
 * Only checks whether Instagram's login form is gone and main navigation icons exist.
 */
internal const val LOGIN_STATE_CHECK_JS =
    "(function(){try{" +
        "var pw=!!document.querySelector('input[type=\"password\"]');" +
        "var lf=!!document.querySelector('form#loginForm, input[name=\"username\"]');" +
        "if(pw||lf)return 'logged_out';" +
        "var nav=!!document.querySelector('a[href=\"/reels/\"], a[href^=\"/reels/\"], a[href*=\"/direct/inbox\"], svg[aria-label=\"Home\"], svg[aria-label=\"Reels\"], svg[aria-label=\"Messages\"]');" +
        "return nav?'logged_in':'unknown';" +
        "}catch(e){return 'unknown';}})()"

internal const val SAFE_DARK_MODE_JS =
    "try{" +
        "var de=document.documentElement;" +
        "if(de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "if(!document.querySelector('meta[name=\"color-scheme\"]')){" +
        "var m=document.createElement('meta');m.name='color-scheme';m.content='dark';" +
        "(document.head||de).appendChild(m);" +
        "}" +
        "var pid='loopin-perf-style';" +
        "if(!document.getElementById(pid)){" +
        "var ps=document.createElement('style');ps.id=pid;" +
        "ps.textContent='html,body{background:#000!important;-webkit-overflow-scrolling:touch;touch-action:pan-y;}'+" +
        "'video{transform:translateZ(0);backface-visibility:hidden;}'+" +
        "'*,*::before,*::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important;}';" +
        "(document.head||de).appendChild(ps);" +
        "}" +
        "}catch(e){}"

/**
 * Hides Instagram Web navigation chrome (top bar, bottom nav tablist, "Open app" promo banners)
 * so Loopin's own native Reels UI owns the screen while keeping the vertical video untouched.
 * Guarded against repeated DOM reflows so swiping Reels stays smooth.
 */
internal const val REELS_ONLY_CLEAN_JS =
    "try{" +
        "var de=document.documentElement;" +
        "if(de.style.colorScheme!=='dark'){de.style.colorScheme='dark';}" +
        "var id='loopin-reels-only-style';" +
        "if(!document.getElementById(id)){" +
        "var s=document.createElement('style');s.id=id;" +
        "s.textContent='" +
        "header[role=\"banner\"],nav[role=\"navigation\"],div[role=\"tablist\"]," +
        "a[href*=\"play.google.com\"],a[href*=\"itunes.apple.com\"]{display:none!important;}" +
        "html,body{background:#000!important;overscroll-behavior-y:contain;-webkit-overflow-scrolling:touch;touch-action:pan-y;}" +
        "video{transform:translateZ(0);backface-visibility:hidden;}" +
        "*,*::before,*::after{backdrop-filter:none!important;-webkit-backdrop-filter:none!important;}" +
        "';" +
        "(document.head||de).appendChild(s);" +
        "}" +
        "if(!document.querySelector('[data-loopin-hidden=\"1\"]')){" +
        "var wh=window.innerHeight||700;" +
        "var links=document.querySelectorAll('a[href=\"/\"],a[href=\"/explore/\"],a[href^=\"/direct/\"]');" +
        "for(var i=0;i<links.length;i++){" +
        "var p=links[i].parentElement;" +
        "var depth=0;" +
        "while(p&&p!==document.body&&depth<8){" +
        "var cs=getComputedStyle(p);" +
        "if(cs.position==='fixed'||cs.position==='sticky'){" +
        "var r=p.getBoundingClientRect();" +
        "if(r.height>0&&r.height<=96&&r.bottom>=wh-24){" +
        "p.style.setProperty('display','none','important');p.setAttribute('data-loopin-hidden','1');i=links.length;break;}}" +
        "p=p.parentElement;depth++;}" +
        "}" +
        "}" +
        "}catch(e){}"

internal const val REMOVE_REELS_ONLY_CLEAN_JS =
    "try{" +
        "var s=document.getElementById('loopin-reels-only-style');if(s)s.remove();" +
        "document.querySelectorAll('[data-loopin-hidden=\"1\"]').forEach(function(el){el.style.removeProperty('display');el.removeAttribute('data-loopin-hidden');});" +
        "}catch(e){}"

internal fun buildScrollReelJs(forward: Boolean): String {
    val dir = if (forward) 1 else -1
    return "try{" +
        "var vh=window.innerHeight||700;" +
        "var videos=Array.from(document.querySelectorAll('video'));" +
        "var scroller=document.scrollingElement||document.documentElement;" +
        "if(videos.length>0){" +
        "var el=videos[0].parentElement;" +
        "while(el&&el!==document.body){" +
        "var cs=getComputedStyle(el);" +
        "if((cs.overflowY==='auto'||cs.overflowY==='scroll')&&el.scrollHeight>el.clientHeight+100){scroller=el;break;}" +
        "el=el.parentElement;" +
        "}" +
        "}" +
        "scroller.scrollBy({top:($dir)*vh*0.92,behavior:'smooth'});" +
        "}catch(e){}"
}

internal fun buildToggleMuteJs(muted: Boolean): String {
    val flag = if (muted) "true" else "false"
    return "try{document.querySelectorAll('video').forEach(function(v){v.muted=$flag;});}catch(e){}"
}

internal fun isInstagramLoginOrAuthUrl(url: String?): Boolean {
    if (url.isNullOrBlank() || url == "about:blank") return true
    return try {
        val uri = URI(url)
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        if (host.contains("facebook.com")) return true
        path.startsWith("/accounts/login") ||
            path.startsWith("/accounts/emailsignup") ||
            path.startsWith("/accounts/onetap") ||
            path.startsWith("/accounts/password") ||
            path.startsWith("/accounts/suspended") ||
            path.startsWith("/challenge") ||
            path.startsWith("/consent") ||
            path.startsWith("/privacy") ||
            path.startsWith("/terms") ||
            path.startsWith("/legal")
    } catch (_: Exception) {
        true
    }
}

internal fun isLikelySignedInInstagramUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (scheme != "https" || !(host == "instagram.com" || host.endsWith(".instagram.com"))) {
            return false
        }
        !isInstagramLoginOrAuthUrl(url)
    } catch (_: Exception) {
        false
    }
}

internal fun isReelsOnlyAllowedPath(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (scheme != "https") return false
        if (!(host == "instagram.com" || host.endsWith(".instagram.com"))) {
            return host.endsWith(".cdninstagram.com") || host.endsWith(".fbcdn.net")
        }
        val path = uri.path?.lowercase().orEmpty()
        path.startsWith("/reels") ||
            path.startsWith("/reel/") ||
            isInstagramLoginOrAuthUrl(url)
    } catch (_: Exception) {
        false
    }
}

/**
 * Animated top popup shown right after the user signs into Instagram in-app.
 * Tapping "Use this account" removes the web toolbar and launches native Reels-only mode.
 */
@Composable
fun UseThisAccountPopup(
    visible: Boolean,
    onUseAccount: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 10.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(22.dp),
                )
                .testTag("ig_use_account_popup"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Instagram signed in",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Switch to app UI · Only Reels",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = onUseAccount,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ig_use_this_account_button"),
                ) {
                    Text(
                        text = "Use account",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ig_dismiss_use_account_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss popup",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Native Loopin Reels-Only overlay chrome wrapping the sandboxed Reels player.
 */
@Composable
fun ReelsOnlyTopOverlay(
    sessionExpired: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onEnterFullScreen: () -> Unit,
    onSignInAgain: () -> Unit,
    onReload: () -> Unit,
    onOpenFullWeb: () -> Unit,
    onOpenInstagramApp: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50.dp),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Only Reels",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Spacer(
                        modifier = Modifier
                            .size(6.dp)
                            .background(MaterialTheme.colorScheme.secondary, CircleShape)
                    )
                    Text(
                        text = "Connected",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                }
            }

            Box {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = CircleShape,
                    ),
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("ig_reels_only_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Instagram account options",
                            tint = Color.White,
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isMuted) "Unmute Reels" else "Mute Reels") },
                        leadingIcon = {
                            Icon(
                                if (isMuted) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleMute()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Full screen") },
                        leadingIcon = { Icon(Icons.Filled.Fullscreen, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEnterFullScreen()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Reload Reels") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onReload()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Open full Instagram web") },
                        leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenFullWeb()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Open Instagram app") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenInstagramApp()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Log out & disconnect", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onLogout()
                        },
                    )
                }
            }
        }

        if (sessionExpired) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Instagram session signed out",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onSignInAgain,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ig_session_signin_button"),
                    ) {
                        Text("Sign in")
                    }
                }
            }
        }
    }
}

@Composable
fun ReelsOnlyActionRail(
    hasDetectedReel: Boolean,
    onShareReel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(end = 14.dp, bottom = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (hasDetectedReel) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.62f),
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(56.dp)
                .border(
                    width = 1.5.dp,
                    color = if (hasDetectedReel) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.25f),
                    shape = CircleShape,
                ),
        ) {
            IconButton(
                onClick = onShareReel,
                modifier = Modifier.testTag("ig_reels_share_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share Reel to Circle",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
