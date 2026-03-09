package com.musicapp.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "songs")
data class Song(
    @PrimaryKey
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val thumbnailUrl: String = "",
    val duration: Long = 0L, // in milliseconds
    val videoId: String = "", // YouTube video ID
    val streamUrl: String = "",
    val isDownloaded: Boolean = false,
    val localPath: String = "",
    val playCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val description: String = "",
    val coverUrl: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_songs", primaryKeys = ["playlistId", "songId"])
data class PlaylistSong(
    val playlistId: Int,
    val songId: String,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithSongs(
    val playlist: Playlist,
    val songs: List<Song>
)

data class SearchResult(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val duration: String,
    val durationMs: Long
)

data class YouTubeSearchResponse(
    @SerializedName("items") val items: List<YouTubeItem> = emptyList()
)

data class YouTubeItem(
    @SerializedName("id") val id: YouTubeId,
    @SerializedName("snippet") val snippet: YouTubeSnippet
)

data class YouTubeId(
    @SerializedName("videoId") val videoId: String = ""
)

data class YouTubeSnippet(
    @SerializedName("title") val title: String = "",
    @SerializedName("channelTitle") val channelTitle: String = "",
    @SerializedName("thumbnails") val thumbnails: YouTubeThumbnails
)

data class YouTubeThumbnails(
    @SerializedName("medium") val medium: YouTubeThumbnail? = null,
    @SerializedName("high") val high: YouTubeThumbnail? = null
)

data class YouTubeThumbnail(
    @SerializedName("url") val url: String = ""
)

data class PlayerState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val progress: Long = 0L,
    val duration: Long = 0L,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0 // 0=off, 1=all, 2=one
)
