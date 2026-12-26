package com.example.data

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.net.URI
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class InstagramOEmbedResponse(
    @param:Json(name = "title") val title: String? = null,
    @param:Json(name = "author_name") val authorName: String? = null,
    @param:Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @param:Json(name = "provider_name") val providerName: String? = null,
)

interface MetaInstagramOEmbedService {
    @GET("v21.0/instagram_oembed")
    suspend fun fetchOEmbed(
        @Query("url") url: String,
        @Query("access_token") accessToken: String,
        @Query("fields") fields: String = "title,author_name,thumbnail_url,provider_name",
    ): InstagramOEmbedResponse
}

data class ParsedReelLink(
    val canonicalUrl: String,
    val shortcode: String,
    val kind: String, // "reel" or "p"
)

data class ReelMetadata(
    val parsedLink: ParsedReelLink,
    val title: String,
    val authorHandle: String,
    val thumbnailUrl: String?,
    val fetchedViaOfficialApi: Boolean,
)

object InstagramReelClient {

    private val allowedHosts = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
        "instagr.am",
        "www.instagr.am",
    )
    private val shortcodeRegex = Regex("^[a-zA-Z0-9_\\-]{3,128}$")
    private val directPathRegex = Regex("^/(reel|reels|p|tv)/([a-zA-Z0-9_\\-]{3,64})(?:/|$)")
    private val profilePathRegex = Regex("^/[a-zA-Z0-9_.]{1,64}/(reel|reels|p|tv)/([a-zA-Z0-9_\\-]{3,64})(?:/|$)")
    private val sharePathRegex = Regex("^/share/(?:(reel|reels|p)/)?([a-zA-Z0-9_\\-]{3,128})(?:/|$)")

    private const val PLACEHOLDER_TOKEN = "MY_INSTAGRAM_ACCESS_TOKEN"

    val hasOfficialAccessToken: Boolean
        get() = BuildConfig.INSTAGRAM_ACCESS_TOKEN.trim().let {
            it.isNotEmpty() && it != PLACEHOLDER_TOKEN
        }

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val redirectOkHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val service: MetaInstagramOEmbedService by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.facebook.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MetaInstagramOEmbedService::class.java)
    }

    /**
     * Strictly validates that the input is a public Instagram Reel/Post/Share URL
     * and extracts its safe canonical HTTPS link and shortcode.
     */
    fun parseAndValidateReelUrl(rawInput: String): ParsedReelLink? {
        val trimmed = rawInput.trim().trimEnd('.', ',', ')', ']', '"', '\'')
        if (trimmed.isEmpty() || trimmed.length > 700) return null
        val normalizedInput = if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
        val uri = try {
            URI(normalizedInput)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme != "https" || host !in allowedHosts) return null
        val path = uri.path ?: return null

        directPathRegex.find(path)?.let { match ->
            val rawKind = match.groupValues[1].lowercase()
            val kind = when (rawKind) {
                "p" -> "p"
                "tv" -> "tv"
                else -> "reel"
            }
            val shortcode = match.groupValues[2]
            if (!shortcodeRegex.matches(shortcode)) return null
            return ParsedReelLink(
                canonicalUrl = "https://www.instagram.com/$kind/$shortcode/",
                shortcode = shortcode,
                kind = kind,
            )
        }

        sharePathRegex.find(path)?.let { match ->
            val subKind = match.groupValues[1].lowercase()
            val token = match.groupValues[2]
            if (!shortcodeRegex.matches(token)) return null
            val prefix = if (subKind.isNotBlank()) "share/$subKind" else "share"
            return ParsedReelLink(
                canonicalUrl = "https://www.instagram.com/$prefix/$token/",
                shortcode = token.take(64),
                kind = "share",
            )
        }

        profilePathRegex.find(path)?.let { match ->
            val firstSegment = path.trimStart('/').substringBefore('/').lowercase()
            if (firstSegment in setOf("share", "accounts", "explore", "direct", "stories", "reel", "reels", "p", "tv")) {
                return null
            }
            val rawKind = match.groupValues[1].lowercase()
            val kind = when (rawKind) {
                "p" -> "p"
                "tv" -> "tv"
                else -> "reel"
            }
            val shortcode = match.groupValues[2]
            if (!shortcodeRegex.matches(shortcode)) return null
            return ParsedReelLink(
                canonicalUrl = "https://www.instagram.com/$kind/$shortcode/",
                shortcode = shortcode,
                kind = kind,
            )
        }

        return null
    }

    private val sharedTextUrlRegex = Regex(
        """https?://(?:www\.|m\.)?(?:instagram\.com|instagr\.am)/(?:(?:[a-zA-Z0-9_.]{1,64}/)?(?:reel|reels|p|tv)|share(?:/(?:reel|reels|p))?)/[a-zA-Z0-9_\-]{3,128}(?:/)?[^\s]*""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Extracts the first valid Instagram Reel/Post/Share link from text shared via Android's
     * Share Sheet (e.g., "https://www.instagram.com/reel/ABC/?igsh=..." or "/share/reel/...").
     */
    fun extractReelUrlFromSharedText(sharedText: String?): ParsedReelLink? {
        if (sharedText.isNullOrBlank()) return null
        val candidate = sharedTextUrlRegex.find(sharedText)?.value ?: sharedText.trim()
        return parseAndValidateReelUrl(candidate)
    }

    fun buildSafeEmbedUrl(parsed: ParsedReelLink): String =
        if (parsed.kind == "share") parsed.canonicalUrl
        else "https://www.instagram.com/${parsed.kind}/${parsed.shortcode}/embed/"

    fun isAllowedWebViewUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host?.lowercase() ?: return false
            scheme == "https" && (
                host == "instagram.com" ||
                    host == "instagr.am" ||
                    host.endsWith(".instagram.com") ||
                    host.endsWith(".cdninstagram.com") ||
                    host.endsWith(".instagramstatic.com") ||
                    host.endsWith(".fbcdn.net")
                )
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveShareRedirectSync(parsed: ParsedReelLink): ParsedReelLink {
        if (parsed.kind != "share") return parsed
        var currentUrl = parsed.canonicalUrl
        repeat(5) {
            val request = okhttp3.Request.Builder()
                .url(currentUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                )
                .get()
                .build()
            try {
                redirectOkHttp.newCall(request).execute().use { resp ->
                    val loc = resp.header("Location")?.trim()
                    if (loc.isNullOrBlank()) return parsed
                    val nextUrl = try {
                        URI(currentUrl).resolve(loc).toString()
                    } catch (_: Exception) {
                        loc
                    }
                    if (!isAllowedWebViewUrl(nextUrl)) return parsed
                    val nextParsed = parseAndValidateReelUrl(nextUrl)
                    if (nextParsed != null && nextParsed.kind != "share") {
                        return nextParsed
                    }
                    currentUrl = nextUrl
                }
            } catch (_: Exception) {
                return parsed
            }
        }
        return parsed
    }

    /**
     * Resolves Instagram /share/ links to canonical reel links and fetches official oEmbed metadata
     * when INSTAGRAM_ACCESS_TOKEN is configured; otherwise returns a validated descriptor.
     */
    suspend fun fetchMetadata(rawUrl: String): Result<ReelMetadata> = withContext(Dispatchers.IO) {
        val initialParsed = parseAndValidateReelUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid https://www.instagram.com/reel/... link")
            )

        val parsed = if (initialParsed.kind == "share") {
            resolveShareRedirectSync(initialParsed)
        } else {
            initialParsed
        }

        val token = BuildConfig.INSTAGRAM_ACCESS_TOKEN.trim()
        if (hasOfficialAccessToken) {
            try {
                val res = service.fetchOEmbed(parsed.canonicalUrl, token)
                val safeThumb = res.thumbnailUrl?.takeIf { it.startsWith("https://") && it.length <= 1000 }
                val handle = res.authorName?.take(100)?.ifBlank { "instagram" } ?: "instagram"
                val title = res.title?.take(200)?.ifBlank { "Shared Reel" } ?: "Shared Reel"
                return@withContext Result.success(
                    ReelMetadata(
                        parsedLink = parsed,
                        title = title,
                        authorHandle = handle,
                        thumbnailUrl = safeThumb,
                        fetchedViaOfficialApi = true,
                    )
                )
            } catch (_: Exception) {
                // Fall back to validated embed metadata if token expired or reel is un-indexed by oEmbed
            }
        }

        Result.success(
            ReelMetadata(
                parsedLink = parsed,
                title = "Instagram Reel · ${parsed.shortcode.take(10)}",
                authorHandle = "public_reel",
                thumbnailUrl = null,
                fetchedViaOfficialApi = false,
            )
        )
    }
}
