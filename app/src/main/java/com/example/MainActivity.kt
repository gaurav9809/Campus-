package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LoopinNotificationManager
import com.example.core.ThemePreferences
import com.example.ui.AuthScreen
import com.example.ui.MainAppHost
import com.example.ui.components.WinterSnowfallOverlay
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.CampusCircleTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingSharedText = MutableStateFlow<String?>(null)
    private val pendingOpenTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingShareIntent(intent)
        }
        val initError = ensureFirebaseInitialized(this)
        setContent {
            val scope = rememberCoroutineScope()
            val selectedTheme by ThemePreferences.observeTheme(this)
                .collectAsStateWithLifecycle(initialValue = AppThemeOption.AURORA)
            val sharedText by pendingSharedText.collectAsStateWithLifecycle()
            val openTabTarget by pendingOpenTab.collectAsStateWithLifecycle()
            var pauseAmbientEffects by remember { mutableStateOf(false) }
            CampusCircleTheme(themeOption = selectedTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppContent(
                        initialError = initError,
                        currentTheme = selectedTheme,
                        onSelectTheme = { option ->
                            scope.launch { ThemePreferences.saveTheme(this@MainActivity, option) }
                        },
                        sharedText = sharedText,
                        onConsumeSharedText = { pendingSharedText.value = null },
                        openTabTarget = openTabTarget,
                        onConsumeOpenTabTarget = { pendingOpenTab.value = null },
                        onReelsActiveChanged = { pauseAmbientEffects = it },
                    )
                    if (selectedTheme == AppThemeOption.WINTER && !pauseAmbientEffects) {
                        WinterSnowfallOverlay(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        val targetTab = incoming?.getStringExtra(LoopinNotificationManager.EXTRA_OPEN_TAB)
        if (!targetTab.isNullOrBlank()) {
            pendingOpenTab.value = targetTab
        }
        if (incoming?.action == Intent.ACTION_SEND && incoming.type?.startsWith("text/") == true) {
            val text = incoming.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            if (!text.isNullOrEmpty()) {
                pendingSharedText.value = text
            }
        }
    }
}

private fun ensureFirebaseInitialized(context: Context): String? {
    return try {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            return null
        }
        val options = FirebaseOptions.fromResource(context)
            ?: return "Missing Firebase resources (google_app_id / project_id). Ensure app/google-services.json is bundled in the APK."
        val app = FirebaseApp.initializeApp(context, options)
        if (app != null || FirebaseApp.getApps(context).isNotEmpty()) {
            null
        } else {
            "FirebaseApp.initializeApp returned null."
        }
    } catch (e: Exception) {
        Log.e("MainActivity", "Firebase initialization failed", e)
        "${e.javaClass.simpleName}: ${e.localizedMessage ?: "initialization error"}"
    }
}

@Composable
private fun AppContent(
    initialError: String?,
    currentTheme: AppThemeOption,
    onSelectTheme: (AppThemeOption) -> Unit,
    sharedText: String?,
    onConsumeSharedText: () -> Unit,
    openTabTarget: String? = null,
    onConsumeOpenTabTarget: () -> Unit = {},
    onReelsActiveChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    var initError by remember { mutableStateOf(initialError) }
    var retryTick by remember { mutableStateOf(0) }

    if (initError != null) {
        FirebaseUnavailableScreen(
            diagnosticDetail = initError,
            onRetry = {
                initError = ensureFirebaseInitialized(context)
                retryTick++
            },
        )
        return
    }

    val authResult = remember(retryTick) {
        try {
            Pair<FirebaseAuth?, String?>(Firebase.auth, null)
        } catch (e: Exception) {
            Log.e("MainActivity", "Firebase.auth unavailable", e)
            Pair(null, "${e.javaClass.simpleName}: ${e.localizedMessage ?: "Firebase Auth unavailable"}")
        }
    }
    val firebaseAuth = authResult.first

    if (firebaseAuth == null) {
        FirebaseUnavailableScreen(
            diagnosticDetail = authResult.second,
            onRetry = {
                initError = ensureFirebaseInitialized(context)
                retryTick++
            },
        )
        return
    }

    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth.currentUser) }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = firebaseAuth.currentUser })
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Friend"
        key(uid) {
            MainAppHost(
                currentUserId = uid,
                displayName = displayName,
                currentTheme = currentTheme,
                onSelectTheme = onSelectTheme,
                sharedText = sharedText,
                onConsumeSharedText = onConsumeSharedText,
                openTabTarget = openTabTarget,
                onConsumeOpenTabTarget = onConsumeOpenTabTarget,
                onReelsActiveChanged = onReelsActiveChanged,
            )
        }
    }
}

@Composable
private fun FirebaseUnavailableScreen(
    diagnosticDetail: String?,
    onRetry: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = "Firebase disconnected",
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Could not connect to Firebase",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Make sure the latest APK was built with app/google-services.json and Google Play services is available on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!diagnosticDetail.isNullOrBlank()) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = diagnosticDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(48.dp)
                    .testTag("firebase_retry_button"),
            ) {
                Text("Retry")
            }
        }
    }
}
