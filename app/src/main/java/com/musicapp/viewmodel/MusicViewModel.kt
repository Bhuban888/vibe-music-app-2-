package com.musicapp.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.musicapp.model.Playlist
import com.musicapp.model.PlayerState
import com.musicapp.model.SearchResult
import com.musicapp.model.Song
import com.musicapp.repository.MusicRepository
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)

    // ─── Library ─────────────────────────────────────────────────────────────
    val allSongs: LiveData<List<Song>> = repository.getAllSongs().asLiveData()
    val downloadedSongs: LiveData<List<Song>> = repository.getDownloadedSongs().asLiveData()
    val recentlyPlayed: LiveData<List<Song>> = repository.getRecentlyPlayed().asLiveData()
    val playlists: LiveData<List<Playlist>> = repository.getAllPlaylists().asLiveData()

    // ─── Search ───────────────────────────────────────────────────────────────
    private val _searchResults = MutableLiveData<List<SearchResult>>()
    val searchResults: LiveData<List<SearchResult>> = _searchResults

    private val _isSearching = MutableLiveData(false)
    val isSearching: LiveData<Boolean> = _isSearching

    private val _searchQuery = MutableLiveData("")
    val searchQuery: LiveData<String> = _searchQuery

    // ─── Player ───────────────────────────────────────────────────────────────
    private val _playerState = MutableLiveData(PlayerState())
    val playerState: LiveData<PlayerState> = _playerState

    private val _isLoadingStream = MutableLiveData(false)
    val isLoadingStream: LiveData<Boolean> = _isLoadingStream

    private val _streamUrl = MutableLiveData<String?>()
    val streamUrl: LiveData<String?> = _streamUrl

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    // ─── Selected Playlist ────────────────────────────────────────────────────
    private val _selectedPlaylistId = MutableLiveData<Int>()

    fun getPlaylistSongs(playlistId: Int) =
        repository.getSongsInPlaylist(playlistId).asLiveData()

    // ─── Search Actions ───────────────────────────────────────────────────────

    fun search(query: String) {
        if (query.isBlank()) return
        _searchQuery.value = query
        _isSearching.value = true
        _searchResults.value = emptyList()

        viewModelScope.launch {
            try {
                val results = repository.searchYouTube(query)
                _searchResults.value = results
            } catch (e: Exception) {
                _error.value = "Search failed: ${e.message}"
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        _searchResults.value = emptyList()
        _searchQuery.value = ""
    }

    // ─── Playback Actions ─────────────────────────────────────────────────────

    fun playSong(song: Song, queue: List<Song> = listOf(song), index: Int = 0) {
        val newState = _playerState.value?.copy(
            currentSong = song,
            queue = queue,
            currentIndex = index,
            isPlaying = true
        ) ?: PlayerState(currentSong = song, queue = queue, currentIndex = index, isPlaying = true)
        _playerState.value = newState

        _isLoadingStream.value = true
        viewModelScope.launch {
            try {
                val url = if (song.isDownloaded && song.localPath.isNotEmpty()) {
                    song.localPath
                } else {
                    repository.getStreamUrl(song.videoId)
                }
                _streamUrl.value = url
                repository.incrementPlayCount(song.id)
                repository.saveSong(song)
            } catch (e: Exception) {
                _error.value = "Playback error: ${e.message}"
            } finally {
                _isLoadingStream.value = false
            }
        }
    }

    fun playFromSearchResult(result: SearchResult, allResults: List<SearchResult> = listOf(result)) {
        viewModelScope.launch {
            val song = repository.searchResultToSong(result)
            val queue = allResults.map { repository.searchResultToSong(it) }
            val index = allResults.indexOf(result)
            playSong(song, queue, index)
        }
    }

    fun togglePlayPause() {
        val current = _playerState.value ?: return
        _playerState.value = current.copy(isPlaying = !current.isPlaying)
    }

    fun playNext() {
        val state = _playerState.value ?: return
        val nextIndex = when {
            state.shuffleEnabled -> (0 until state.queue.size).random()
            state.currentIndex < state.queue.size - 1 -> state.currentIndex + 1
            state.repeatMode == 1 -> 0
            else -> return
        }
        if (nextIndex < state.queue.size) {
            playSong(state.queue[nextIndex], state.queue, nextIndex)
        }
    }

    fun playPrevious() {
        val state = _playerState.value ?: return
        val prevIndex = if (state.currentIndex > 0) state.currentIndex - 1
                        else if (state.repeatMode == 1) state.queue.size - 1
                        else return
        playSong(state.queue[prevIndex], state.queue, prevIndex)
    }

    fun toggleShuffle() {
        val state = _playerState.value ?: return
        _playerState.value = state.copy(shuffleEnabled = !state.shuffleEnabled)
    }

    fun toggleRepeat() {
        val state = _playerState.value ?: return
        val nextMode = (state.repeatMode + 1) % 3
        _playerState.value = state.copy(repeatMode = nextMode)
    }

    fun updateProgress(progress: Long, duration: Long) {
        val state = _playerState.value ?: return
        _playerState.value = state.copy(progress = progress, duration = duration)
    }

    fun setPlaying(isPlaying: Boolean) {
        val state = _playerState.value ?: return
        _playerState.value = state.copy(isPlaying = isPlaying)
    }

    // ─── Library Actions ──────────────────────────────────────────────────────

    fun createPlaylist(name: String) {
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch { repository.deletePlaylist(playlist) }
    }

    fun addSongToPlaylist(playlistId: Int, songId: String) {
        viewModelScope.launch { repository.addSongToPlaylist(playlistId, songId) }
    }

    fun removeSongFromPlaylist(playlistId: Int, songId: String) {
        viewModelScope.launch { repository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun deleteSong(song: Song) {
        viewModelScope.launch { repository.deleteSong(song) }
    }

    fun clearError() { _error.value = null }
}
