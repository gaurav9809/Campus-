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

    private val allowedHosts = setOf("instagram.com", "www.instagram.com", "m.instagram.com")
    private val shortcodeRegex = Regex("^[a-zA-Z0-9_\\-]{3,64}$")
    private val pathRegex = Regex("^/(reel|reels|p)/([a-zA-Z0-9_\\-]{3,64})/?")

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

    private val service: MetaInstagramOEmbedService by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.facebook.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MetaInstagramOEmbedService::class.java)
    }

    /**
     * Strictly validates that the input is a public HTTPS Instagram Reel/Post URL
     * and extracts its safe canonical link and shortcode.
     */
    fun parseAndValidateReelUrl(rawInput: String): ParsedReelLink? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.length > 500) return null
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme != "https" || host !in allowedHosts) return null
        val path = uri.path ?: return null
        val match = pathRegex.find(path) ?: return null
        val kind = if (match.groupValues[1] == "p") "p" else "reel"
        val shortcode = match.groupValues[2]
        if (!shortcodeRegex.matches(shortcode)) return null
        return ParsedReelLink(
            canonicalUrl = "https://www.instagram.com/$kind/$shortcode/",
            shortcode = shortcode,
            kind = kind,
        )
    }

    private val sharedTextUrlRegex = Regex(
        """https://(?:www\.|m\.)?instagram\.com/(?:reel|reels|p)/[a-zA-Z0-9_\-]{3,64}(?:/)?[^\s]*""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Extracts the first valid Instagram Reel/Post link from text shared via Android's
     * Share Sheet (e.g., "Check out this reel https://www.instagram.com/reel/ABC/?igsh=...").
     */
    fun extractReelUrlFromSharedText(sharedText: String?): ParsedReelLink? {
        if (sharedText.isNullOrBlank()) return null
        val candidate = sharedTextUrlRegex.find(sharedText)?.value ?: sharedText.trim()
        return parseAndValidateReelUrl(candidate)
    }

    fun buildSafeEmbedUrl(parsed: ParsedReelLink): String =
        "https://www.instagram.com/${parsed.kind}/${parsed.shortcode}/embed/"

    fun isAllowedWebViewUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host?.lowercase() ?: return false
            scheme == "https" && (
                host == "instagram.com" ||
                    host.endsWith(".instagram.com") ||
                    host.endsWith(".cdninstagram.com") ||
                    host.endsWith(".fbcdn.net")
                )
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Fetches official oEmbed metadata via Meta Graph API when INSTAGRAM_ACCESS_TOKEN
     * is configured in AI Studio Secrets; otherwise returns a validated embed-ready descriptor
     * so friends can still play public Reel links inside the app without an Instagram account.
     */
    suspend fun fetchMetadata(rawUrl: String): Result<ReelMetadata> = withContext(Dispatchers.IO) {
        val parsed = parseAndValidateReelUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid https://www.instagram.com/reel/... link")
            )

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
