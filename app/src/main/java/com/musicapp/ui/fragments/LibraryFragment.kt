package com.musicapp.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.musicapp.R
import com.musicapp.databinding.FragmentLibraryBinding
import com.musicapp.model.Playlist
import com.musicapp.ui.adapters.PlaylistAdapter
import com.musicapp.ui.adapters.SongAdapter
import com.musicapp.viewmodel.MusicViewModel

class LibraryFragment : Fragment() {

    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MusicViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupTabs()
        setupFab()
    }

    private fun setupTabs() {
        val songAdapter = SongAdapter(
            onSongClick = { song, songs -> viewModel.playSong(song, songs) },
            onSongLongClick = { song -> showSongOptions(song) }
        )
        binding.rvSongs.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = songAdapter
        }

        val playlistAdapter = PlaylistAdapter(
            onPlaylistClick = { playlist -> showPlaylistFragment(playlist) },
            onPlaylistLongClick = { playlist -> showPlaylistOptions(playlist) }
        )
        binding.rvPlaylists.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = playlistAdapter
        }

        viewModel.allSongs.observe(viewLifecycleOwner) { songs ->
            songAdapter.submitList(songs)
            binding.tvSongsEmpty.visibility = if (songs.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.playlists.observe(viewLifecycleOwner) { playlists ->
            playlistAdapter.submitList(playlists)
            binding.tvPlaylistsEmpty.visibility = if (playlists.isEmpty()) View.VISIBLE else View.GONE
        }

        binding.tabLayout.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                when (tab.position) {
                    0 -> { binding.rvSongs.visibility = View.VISIBLE; binding.rvPlaylists.visibility = View.GONE; binding.fab.show() }
                    1 -> { binding.rvSongs.visibility = View.GONE; binding.rvPlaylists.visibility = View.VISIBLE; binding.fab.show() }
                }
            }
            override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab) {}
            override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab) {}
        })
    }

    private fun setupFab() {
        binding.fab.setOnClickListener {
            if (binding.tabLayout.selectedTabPosition == 1) {
                showCreatePlaylistDialog()
            }
        }
    }

    private fun showCreatePlaylistDialog() {
        val input = TextInputEditText(requireContext()).apply {
            hint = "Playlist name"
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("New Playlist")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text?.toString()?.trim() ?: return@setPositiveButton
                if (name.isNotEmpty()) viewModel.createPlaylist(name)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSongOptions(song: com.musicapp.model.Song) {
        val options = arrayOf("Add to Playlist", "Delete from Library")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(song.title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showAddToPlaylistDialog(song)
                    1 -> viewModel.deleteSong(song)
                }
            }.show()
    }

    private fun showAddToPlaylistDialog(song: com.musicapp.model.Song) {
        val playlists = viewModel.playlists.value ?: return
        if (playlists.isEmpty()) {
            showCreatePlaylistDialog(); return
        }
        val names = playlists.map { it.name }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add to Playlist")
            .setItems(names) { _, which ->
                viewModel.addSongToPlaylist(playlists[which].id, song.id)
            }.show()
    }

    private fun showPlaylistOptions(playlist: Playlist) {
        val options = arrayOf("Delete Playlist")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(playlist.name)
            .setItems(options) { _, which ->
                when (which) { 0 -> viewModel.deletePlaylist(playlist) }
            }.show()
    }

    private fun showPlaylistFragment(playlist: Playlist) {
        val fragment = PlaylistDetailFragment.newInstance(playlist.id, playlist.name)
        parentFragmentManager.beginTransaction()
            .replace(R.id.nav_host_fragment, fragment)
            .addToBackStack(null)
            .commit()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
