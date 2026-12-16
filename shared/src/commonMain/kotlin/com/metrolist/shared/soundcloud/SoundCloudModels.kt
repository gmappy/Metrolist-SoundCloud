package com.metrolist.shared.soundcloud

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SoundCloudUser(
    val urn: String = "",
    val username: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("permalink_url") val permalinkUrl: String? = null,
)

@Serializable
data class SoundCloudTranscoding(
    val url: String = "",
    val preset: String? = null,
    val duration: Long? = null,
    val snipped: Boolean = false,
    val format: SoundCloudTranscodingFormat? = null,
    val quality: String? = null,
)

@Serializable
data class SoundCloudTranscodingFormat(
    val protocol: String? = null,
    val mime_type: String? = null,
)

@Serializable
data class SoundCloudMedia(
    val transcodings: List<SoundCloudTranscoding> = emptyList(),
)

@Serializable
data class SoundCloudTrack(
    val urn: String = "",
    val id: Long? = null,
    val title: String = "",
    @SerialName("permalink_url") val permalinkUrl: String? = null,
    @SerialName("artwork_url") val artworkUrl: String? = null,
    val duration: Long = 0L,
    @SerialName("user") val user: SoundCloudUser? = null,
    val access: String? = null,
    @SerialName("policy") val policy: String? = null,
    @SerialName("streamable") val streamable: Boolean? = null,
    @SerialName("media") val media: SoundCloudMedia? = null,
    @SerialName("genre") val genre: String? = null,
    @SerialName("tag_list") val tagList: String? = null,
)

@Serializable
data class SoundCloudPlaylist(
    val urn: String = "",
    val id: Long? = null,
    val title: String = "",
    @SerialName("permalink_url") val permalinkUrl: String? = null,
    @SerialName("artwork_url") val artworkUrl: String? = null,
    val description: String? = null,
    @SerialName("track_count") val trackCount: Int = 0,
    val tracks: List<SoundCloudTrack> = emptyList(),
    val user: SoundCloudUser? = null,
)

@Serializable
data class SoundCloudCollectionResponse<T>(
    val collection: List<T> = emptyList(),
    @SerialName("next_href") val nextHref: String? = null,
)

@Serializable
data class SoundCloudStreamsResponse(
    @SerialName("hls_aac_160_url") val hlsAac160Url: String? = null,
    @SerialName("hls_mp3_128_url") val hlsMp3128Url: String? = null,
    @SerialName("hls_opus_64_url") val hlsOpus64Url: String? = null,
    @SerialName("hls_aac_256_url") val hlsAac256Url: String? = null,
    @SerialName("http_mp3_128_url") val httpMp3128Url: String? = null,
    @SerialName("preview_mp3_128_url") val previewMp3128Url: String? = null,
)

@Serializable
data class SoundCloudTokenResponse(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("scope") val scope: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
)

@Serializable
data class SoundCloudMe(
    val urn: String = "",
    val username: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("permalink_url") val permalinkUrl: String? = null,
)

sealed class SoundCloudApiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Unauthorized(message: String = "SoundCloud unauthorized", cause: Throwable? = null) : SoundCloudApiException(message, cause)
    class RateLimited(val retryAfterSeconds: Long? = null, message: String = "SoundCloud rate limited", cause: Throwable? = null) : SoundCloudApiException(message, cause)
    class NotFound(message: String = "SoundCloud resource not found", cause: Throwable? = null) : SoundCloudApiException(message, cause)
    class Blocked(message: String = "SoundCloud track is blocked/unavailable", cause: Throwable? = null) : SoundCloudApiException(message, cause)
    class Network(message: String = "SoundCloud network error", cause: Throwable? = null) : SoundCloudApiException(message, cause)
    class Api(val code: Int, message: String, cause: Throwable? = null) : SoundCloudApiException(message, cause)
}
