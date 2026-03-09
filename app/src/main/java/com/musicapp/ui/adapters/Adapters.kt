package com.musicapp.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.musicapp.R
import com.musicapp.databinding.ItemSearchResultBinding
import com.musicapp.databinding.ItemSongBinding
import com.musicapp.databinding.ItemPlaylistBinding
import com.musicapp.model.Playlist
import com.musicapp.model.SearchResult
import com.musicapp.model.Song
import java.util.concurrent.TimeUnit

class SearchResultAdapter(
    private val onItemClick: (SearchResult, List<SearchResult>) -> Unit
) : ListAdapter<SearchResult, SearchResultAdapter.ViewHolder>(DIFF_CALLBACK) {

    inner class ViewHolder(private val binding: ItemSearchResultBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(result: SearchResult) {
            binding.tvTitle.text = result.title
            binding.tvArtist.text = result.artist
            binding.tvDuration.text = result.duration
            Glide.with(binding.ivThumbnail)
                .load(result.thumbnailUrl)
                .placeholder(R.drawable.ic_music_note)
                .centerCrop()
                .into(binding.ivThumbnail)
            binding.root.setOnClickListener {
                onItemClick(result, currentList)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemSearchResultBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<SearchResult>() {
            override fun areItemsTheSame(a: SearchResult, b: SearchResult) = a.videoId == b.videoId
            override fun areContentsTheSame(a: SearchResult, b: SearchResult) = a == b
        }
    }
}

class SongAdapter(
    private val onSongClick: (Song, List<Song>) -> Unit,
    private val onSongLongClick: ((Song) -> Unit)? = null
) : ListAdapter<Song, SongAdapter.ViewHolder>(DIFF_CALLBACK) {

    inner class ViewHolder(private val binding: ItemSongBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(song: Song) {
            binding.tvTitle.text = song.title
            binding.tvArtist.text = song.artist
            binding.tvDuration.text = formatDuration(song.duration)
            Glide.with(binding.ivThumbnail)
                .load(song.thumbnailUrl)
                .placeholder(R.drawable.ic_music_note)
                .centerCrop()
                .into(binding.ivThumbnail)
            if (song.isDownloaded) {
                binding.ivDownloaded.visibility = android.view.View.VISIBLE
            } else {
                binding.ivDownloaded.visibility = android.view.View.GONE
            }
            binding.root.setOnClickListener { onSongClick(song, currentList) }
            binding.root.setOnLongClickListener {
                onSongLongClick?.invoke(song)
                true
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemSongBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    private fun formatDuration(ms: Long): String {
        if (ms == 0L) return ""
        val m = TimeUnit.MILLISECONDS.toMinutes(ms)
        val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return String.format("%d:%02d", m, s)
    }

    companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Song>() {
            override fun areItemsTheSame(a: Song, b: Song) = a.id == b.id
            override fun areContentsTheSame(a: Song, b: Song) = a == b
        }
    }
}

class PlaylistAdapter(
    private val onPlaylistClick: (Playlist) -> Unit,
    private val onPlaylistLongClick: (Playlist) -> Unit
) : ListAdapter<Playlist, PlaylistAdapter.ViewHolder>(DIFF_CALLBACK) {

    inner class ViewHolder(private val binding: ItemPlaylistBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(playlist: Playlist) {
            binding.tvName.text = playlist.name
            binding.tvDescription.text = playlist.description.ifEmpty { "Playlist" }
            binding.root.setOnClickListener { onPlaylistClick(playlist) }
            binding.root.setOnLongClickListener { onPlaylistLongClick(playlist); true }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemPlaylistBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Playlist>() {
            override fun areItemsTheSame(a: Playlist, b: Playlist) = a.id == b.id
            override fun areContentsTheSame(a: Playlist, b: Playlist) = a == b
        }
    }
}
