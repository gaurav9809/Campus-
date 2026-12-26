package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.data.AppUpdateConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val sourceLabel: String,
)

object AppUpdateChecker {

    private val repoSlugRegex = Regex("^[A-Za-z0-9_.\\-]+/[A-Za-z0-9_.\\-]+$")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun isVersionNewer(remoteCode: Int, remoteName: String): Boolean {
        if (remoteCode > BuildConfig.VERSION_CODE) return true
        return compareSemVer(remoteName, BuildConfig.VERSION_NAME) > 0
    }

    internal fun compareSemVer(remoteRaw: String, localRaw: String): Int {
        val remoteParts = parseNumericParts(remoteRaw)
        val localParts = parseNumericParts(localRaw)
        if (remoteParts.isEmpty()) return 0
        val count = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until count) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    private fun parseNumericParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .mapNotNull { part -> part.filter(Char::isDigit).toIntOrNull() }
    }

    suspend fun checkForUpdate(firestoreConfig: AppUpdateConfig?): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            val firestoreCandidate = firestoreConfig?.let { cfg ->
                val safeUrl = cfg.apkUrl?.trim()?.takeIf { it.startsWith("https://") }
                if (safeUrl != null && isVersionNewer(cfg.latestVersionCode.toInt(), cfg.latestVersionName)) {
                    AppUpdateInfo(
                        versionCode = cfg.latestVersionCode.toInt(),
                        versionName = cfg.latestVersionName,
                        downloadUrl = safeUrl,
                        releaseNotes = cfg.releaseNotes.orEmpty(),
                        sourceLabel = "In-App Update",
                    )
                } else null
            }

            val repo = firestoreConfig?.githubRepo?.trim().orEmpty()
            val githubCandidate = if (repoSlugRegex.matches(repo)) {
                fetchGithubLatestRelease(repo)
            } else null

            when {
                githubCandidate != null && firestoreCandidate != null -> {
                    val cmp = compareSemVer(githubCandidate.versionName, firestoreCandidate.versionName)
                    if (cmp >= 0) githubCandidate else firestoreCandidate
                }
                githubCandidate != null -> githubCandidate
                else -> firestoreCandidate
            }
        }

    private fun fetchGithubLatestRelease(repoSlug: String): AppUpdateInfo? {
        return try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repoSlug/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Loopin-Android/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) return null
                val json = JSONObject(bodyStr)
                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return null
                }
                val tag = json.optString("tag_name").trim()
                val versionName = tag.removePrefix("v").removePrefix("V").ifBlank { return null }
                if (!isVersionNewer(0, versionName)) return null

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                            apkUrl = url
                            break
                        }
                    }
                }
                val htmlUrl = json.optString("html_url").trim().takeIf { it.startsWith("https://") }
                val downloadUrl = apkUrl ?: htmlUrl ?: return null
                val notes = json.optString("body").trim().take(600)

                AppUpdateInfo(
                    versionCode = BuildConfig.VERSION_CODE + 1,
                    versionName = versionName,
                    downloadUrl = downloadUrl,
                    releaseNotes = notes,
                    sourceLabel = "GitHub Release",
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun openDownloadUrl(context: Context, url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
