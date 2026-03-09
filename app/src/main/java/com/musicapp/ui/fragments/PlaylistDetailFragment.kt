package com.musicapp.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.musicapp.databinding.FragmentPlaylistDetailBinding
import com.musicapp.ui.adapters.SongAdapter
import com.musicapp.viewmodel.MusicViewModel

class PlaylistDetailFragment : Fragment() {

    private var _binding: FragmentPlaylistDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MusicViewModel by activityViewModels()

    companion object {
        fun newInstance(playlistId: Int, playlistName: String) = PlaylistDetailFragment().apply {
            arguments = Bundle().apply {
                putInt("playlistId", playlistId)
                putString("playlistName", playlistName)
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlaylistDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val playlistId = arguments?.getInt("playlistId") ?: return
        val playlistName = arguments?.getString("playlistName") ?: "Playlist"

        binding.tvPlaylistName.text = playlistName
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }

        val adapter = SongAdapter { song, songs -> viewModel.playSong(song, songs) }
        binding.rvSongs.apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        viewModel.getPlaylistSongs(playlistId).observe(viewLifecycleOwner) { songs ->
            adapter.submitList(songs)
            binding.tvSongCount.text = "${songs.size} songs"
            binding.btnPlayAll.setOnClickListener {
                if (songs.isNotEmpty()) viewModel.playSong(songs[0], songs, 0)
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
