package com.metrolist.shared.soundcloud

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json

interface SoundCloudApi {
    suspend fun me(accessToken: String): SoundCloudMe
    suspend fun searchTracks(accessToken: String, query: String, limit: Int = 20): List<SoundCloudTrack>
    suspend fun resolve(accessToken: String, url: String): SoundCloudTrack
    suspend fun track(accessToken: String, urn: String): SoundCloudTrack
    suspend fun trackStreams(accessToken: String, urn: String): SoundCloudStreamsResponse
    suspend fun myPlaylists(accessToken: String, limit: Int = 50): List<SoundCloudPlaylist>
    suspend fun myLikedTracks(accessToken: String, limit: Int = 50): List<SoundCloudTrack>
    suspend fun playlist(accessToken: String, urn: String): SoundCloudPlaylist
    suspend fun exchangeCode(
        clientId: String,
        clientSecret: String,
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): SoundCloudTokenResponse
    suspend fun refreshToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String,
    ): SoundCloudTokenResponse
}

class KtorSoundCloudApi(
    private val client: HttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false },
    private val apiBase: String = "https://api.soundcloud.com",
    private val authBase: String = "https://secure.soundcloud.com",
) : SoundCloudApi {

    override suspend fun me(accessToken: String): SoundCloudMe =
        getJson("$apiBase/me", accessToken)

    override suspend fun searchTracks(accessToken: String, query: String, limit: Int): List<SoundCloudTrack> {
        val resp: SoundCloudCollectionResponse<SoundCloudTrack> = getJson("$apiBase/tracks", accessToken) {
            parameter("q", query)
            parameter("limit", limit.coerceIn(1, 200))
            parameter("access", "playable,preview")
            parameter("linked_partitioning", "true")
        }
        return resp.collection
    }

    override suspend fun resolve(accessToken: String, url: String): SoundCloudTrack =
        getJson("$apiBase/resolve", accessToken) { parameter("url", url) }

    override suspend fun track(accessToken: String, urn: String): SoundCloudTrack =
        getJson("$apiBase/tracks/${urn.encodeURLParameter()}", accessToken)

    override suspend fun trackStreams(accessToken: String, urn: String): SoundCloudStreamsResponse =
        getJson("$apiBase/tracks/${urn.encodeURLParameter()}/streams", accessToken)

    override suspend fun myPlaylists(accessToken: String, limit: Int): List<SoundCloudPlaylist> {
        val resp: SoundCloudCollectionResponse<SoundCloudPlaylist> = getJson("$apiBase/me/playlists", accessToken) {
            parameter("limit", limit.coerceIn(1, 200))
            parameter("linked_partitioning", "true")
            parameter("show_tracks", "true")
        }
        return resp.collection
    }

    override suspend fun myLikedTracks(accessToken: String, limit: Int): List<SoundCloudTrack> {
        val resp: SoundCloudCollectionResponse<SoundCloudTrack> = getJson("$apiBase/me/likes/tracks", accessToken) {
            parameter("limit", limit.coerceIn(1, 200))
            parameter("linked_partitioning", "true")
            parameter("access", "playable,preview")
        }
        return resp.collection
    }

    override suspend fun playlist(accessToken: String, urn: String): SoundCloudPlaylist =
        getJson("$apiBase/playlists/${urn.encodeURLParameter()}", accessToken) {
            parameter("show_tracks", "true")
        }

    override suspend fun exchangeCode(
        clientId: String,
        clientSecret: String,
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): SoundCloudTokenResponse {
        val response = client.post("$authBase/oauth/token") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(
                "grant_type=authorization_code" +
                    "&client_id=${clientId.encodeURLParameter()}" +
                    "&client_secret=${clientSecret.encodeURLParameter()}" +
                    "&code=${code.encodeURLParameter()}" +
                    "&redirect_uri=${redirectUri.encodeURLParameter()}" +
                    "&code_verifier=${codeVerifier.encodeURLParameter()}"
            )
        }
        return parseTokenResponse(response)
    }

    override suspend fun refreshToken(
        clientId: String,
        clientSecret: String,
        refreshToken: String,
    ): SoundCloudTokenResponse {
        val response = client.post("$authBase/oauth/token") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(
                "grant_type=refresh_token" +
                    "&client_id=${clientId.encodeURLParameter()}" +
                    "&client_secret=${clientSecret.encodeURLParameter()}" +
                    "&refresh_token=${refreshToken.encodeURLParameter()}"
            )
        }
        return parseTokenResponse(response)
    }

    private suspend inline fun <reified T> getJson(
        url: String,
        accessToken: String,
        crossinline block: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {},
    ): T {
        val response = client.get(url) {
            header(HttpHeaders.Authorization, "OAuth $accessToken")
            header(HttpHeaders.Accept, "application/json; charset=utf-8")
            block()
        }
        return parseResponse(response)
    }

    private suspend inline fun <reified T> parseResponse(response: HttpResponse): T {
        if (response.status.isSuccess()) return response.body()
        val body = runCatching { response.bodyAsText() }.getOrDefault("")
        throw when (response.status) {
            HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden -> SoundCloudApiException.Unauthorized("SoundCloud ${response.status.value}: $body")
            HttpStatusCode.TooManyRequests -> {
                val retry = response.headers["Retry-After"]?.toLongOrNull()
                SoundCloudApiException.RateLimited(retry, "SoundCloud rate limited: $body")
            }
            HttpStatusCode.NotFound, HttpStatusCode.Gone -> SoundCloudApiException.NotFound("SoundCloud ${response.status.value}: $body")
            else -> SoundCloudApiException.Api(response.status.value, "SoundCloud ${response.status.value}: $body")
        }
    }

    private suspend fun parseTokenResponse(response: HttpResponse): SoundCloudTokenResponse {
        if (response.status.isSuccess()) return response.body()
        val body = runCatching { response.bodyAsText() }.getOrDefault("")
        throw when (response.status) {
            HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden -> SoundCloudApiException.Unauthorized("SoundCloud token error ${response.status.value}: $body")
            HttpStatusCode.TooManyRequests -> SoundCloudApiException.RateLimited(message = "SoundCloud token rate limited: $body")
            else -> SoundCloudApiException.Api(response.status.value, "SoundCloud token error ${response.status.value}: $body")
        }
    }
}
