package com.musicapp.repository

import android.content.Context
import android.util.Log
import com.musicapp.model.SearchResult
import com.musicapp.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Repository for fetching YouTube music data without ads.
 * Uses YouTube's internal API (same as used by youtube-dl/yt-dlp) to extract
 * stream URLs directly, bypassing the ad-serving layer.
 */
class MusicRepository(private val context: Context) {

    private val db = MusicDatabase.getDatabase(context)
    private val songDao = db.songDao()
    private val playlistDao = db.playlistDao()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 11; Pixel 5) AppleWebKit/537.36")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            chain.proceed(request)
        }
        .build()

    // ─── Local DB ───────────────────────────────────────────────────────────

    fun getAllSongs(): Flow<List<Song>> = songDao.getAllSongs()
    fun getDownloadedSongs(): Flow<List<Song>> = songDao.getDownloadedSongs()
    fun getRecentlyPlayed(): Flow<List<Song>> = songDao.getRecentlyPlayed()
    fun getAllPlaylists() = playlistDao.getAllPlaylists()
    fun getSongsInPlaylist(playlistId: Int) = playlistDao.getSongsInPlaylist(playlistId)
    fun searchLocalSongs(query: String) = songDao.searchLocalSongs(query)

    suspend fun saveSong(song: Song) = songDao.insertSong(song)
    suspend fun deleteSong(song: Song) = songDao.deleteSong(song)
    suspend fun incrementPlayCount(id: String) = songDao.incrementPlayCount(id)

    suspend fun createPlaylist(name: String, description: String = ""): Long =
        playlistDao.insertPlaylist(com.musicapp.model.Playlist(name = name, description = description))

    suspend fun deletePlaylist(playlist: com.musicapp.model.Playlist) =
        playlistDao.deletePlaylist(playlist)

    suspend fun addSongToPlaylist(playlistId: Int, songId: String) {
        val count = playlistDao.getSongCount(playlistId)
        playlistDao.addSongToPlaylist(
            com.musicapp.model.PlaylistSong(playlistId, songId, count)
        )
    }

    suspend fun removeSongFromPlaylist(playlistId: Int, songId: String) =
        playlistDao.removeSongFromPlaylist(
            com.musicapp.model.PlaylistSong(playlistId, songId)
        )

    // ─── YouTube Search ──────────────────────────────────────────────────────

    suspend fun searchYouTube(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode("$query music", "UTF-8")
            // Use YouTube's suggest/autocomplete + scrape search results
            val searchUrl = "https://www.youtube.com/results?search_query=$encodedQuery&sp=EgIQAQ%3D%3D"
            val request = Request.Builder().url(searchUrl).build()
            val response = client.newCall(request).execute()
            val html = response.body?.string() ?: return@withContext emptyList()

            parseYouTubeSearchResults(html)
        } catch (e: Exception) {
            Log.e("MusicRepository", "Search error: ${e.message}")
            emptyList()
        }
    }

    private fun parseYouTubeSearchResults(html: String): List<SearchResult> {
        val results = mutableListOf<SearchResult>()
        try {
            val startMarker = "var ytInitialData = "
            val startIdx = html.indexOf(startMarker)
            if (startIdx == -1) return results

            val jsonStart = startIdx + startMarker.length
            var braceCount = 0
            var jsonEnd = jsonStart
            for (i in jsonStart until minOf(jsonStart + 500000, html.length)) {
                when (html[i]) {
                    '{' -> braceCount++
                    '}' -> {
                        braceCount--
                        if (braceCount == 0) { jsonEnd = i + 1; break }
                    }
                }
            }

            val json = JSONObject(html.substring(jsonStart, jsonEnd))
            val contents = json
                .getJSONObject("contents")
                .getJSONObject("twoColumnSearchResultsRenderer")
                .getJSONObject("primaryContents")
                .getJSONObject("sectionListRenderer")
                .getJSONArray("contents")

            for (i in 0 until contents.length()) {
                try {
                    val section = contents.getJSONObject(i)
                    if (!section.has("itemSectionRenderer")) continue
                    val items = section.getJSONObject("itemSectionRenderer").getJSONArray("contents")

                    for (j in 0 until items.length()) {
                        if (results.size >= 20) break
                        try {
                            val item = items.getJSONObject(j)
                            if (!item.has("videoRenderer")) continue
                            val video = item.getJSONObject("videoRenderer")

                            val videoId = video.getString("videoId")
                            val title = video.getJSONObject("title")
                                .getJSONArray("runs").getJSONObject(0).getString("text")
                            val channel = video.getJSONObject("ownerText")
                                .getJSONArray("runs").getJSONObject(0).getString("text")
                            val thumbnail = video.getJSONObject("thumbnail")
                                .getJSONArray("thumbnails")
                                .let { thumbs ->
                                    val idx = if (thumbs.length() > 1) 1 else 0
                                    thumbs.getJSONObject(idx).getString("url")
                                }
                            val durationText = video.optJSONObject("lengthText")
                                ?.getString("simpleText") ?: "0:00"

                            results.add(SearchResult(
                                videoId = videoId,
                                title = title,
                                artist = channel,
                                thumbnailUrl = thumbnail,
                                duration = durationText,
                                durationMs = parseDuration(durationText)
                            ))
                        } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Parse error: ${e.message}")
        }
        return results
    }

    // ─── Stream URL Extraction ───────────────────────────────────────────────

    /**
     * Extract a direct audio stream URL from a YouTube video ID.
     * This uses YouTube's player API with a web client config to get
     * the adaptive audio formats (no ads injected in this flow).
     */
    suspend fun getStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        try {
            val playerUrl = "https://www.youtube.com/watch?v=$videoId"
            val request = Request.Builder().url(playerUrl).build()
            val html = client.newCall(request).execute().body?.string() ?: return@withContext null

            // Extract ytInitialPlayerResponse
            val marker = "ytInitialPlayerResponse = "
            val start = html.indexOf(marker)
            if (start == -1) return@withContext null

            val jsonStart = start + marker.length
            var braceCount = 0
            var jsonEnd = jsonStart
            for (i in jsonStart until minOf(jsonStart + 200000, html.length)) {
                when (html[i]) {
                    '{' -> braceCount++
                    '}' -> {
                        braceCount--
                        if (braceCount == 0) { jsonEnd = i + 1; break }
                    }
                }
            }

            val playerJson = JSONObject(html.substring(jsonStart, jsonEnd))
            val streamingData = playerJson.optJSONObject("streamingData") ?: return@withContext null
            val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats") ?: return@withContext null

            // Find best audio-only format (prefer opus/webm, fallback to mp4a)
            var bestUrl: String? = null
            var bestBitrate = 0

            for (i in 0 until adaptiveFormats.length()) {
                val fmt = adaptiveFormats.getJSONObject(i)
                val mimeType = fmt.optString("mimeType", "")
                if (!mimeType.startsWith("audio/")) continue

                val bitrate = fmt.optInt("averageBitrate", fmt.optInt("bitrate", 0))
                if (bitrate > bestBitrate) {
                    val url = fmt.optString("url", "")
                    if (url.isNotEmpty()) {
                        bestUrl = url
                        bestBitrate = bitrate
                    }
                }
            }

            bestUrl
        } catch (e: Exception) {
            Log.e("MusicRepository", "Stream extraction error: ${e.message}")
            null
        }
    }

    suspend fun searchResultToSong(result: SearchResult): Song {
        return Song(
            id = result.videoId,
            videoId = result.videoId,
            title = result.title,
            artist = result.artist,
            thumbnailUrl = result.thumbnailUrl,
            duration = result.durationMs
        )
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private fun parseDuration(duration: String): Long {
        return try {
            val parts = duration.split(":").map { it.toLong() }
            when (parts.size) {
                3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000
                2 -> (parts[0] * 60 + parts[1]) * 1000
                else -> 0L
            }
        } catch (_: Exception) { 0L }
    }
}
