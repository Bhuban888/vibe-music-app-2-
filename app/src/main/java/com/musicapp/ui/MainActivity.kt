package com.musicapp.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.bumptech.glide.Glide
import com.musicapp.R
import com.musicapp.databinding.ActivityMainBinding
import com.musicapp.viewmodel.MusicViewModel

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    val viewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()
        setupMiniPlayer()
        observeViewModel()
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        binding.bottomNavigation.setupWithNavController(navController)
    }

    private fun setupMiniPlayer() {
        binding.miniPlayer.root.setOnClickListener {
            startActivity(Intent(this, PlayerActivity::class.java))
        }

        binding.miniPlayer.btnPlayPause.setOnClickListener {
            viewModel.togglePlayPause()
        }

        binding.miniPlayer.btnNext.setOnClickListener {
            viewModel.playNext()
        }
    }

    private fun observeViewModel() {
        viewModel.playerState.observe(this) { state ->
            if (state.currentSong != null) {
                binding.miniPlayer.root.visibility = View.VISIBLE
                binding.miniPlayer.tvTitle.text = state.currentSong.title
                binding.miniPlayer.tvArtist.text = state.currentSong.artist
                binding.miniPlayer.btnPlayPause.setImageResource(
                    if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                )
                Glide.with(this)
                    .load(state.currentSong.thumbnailUrl)
                    .placeholder(R.drawable.ic_music_note)
                    .into(binding.miniPlayer.ivThumbnail)

                // Update progress bar
                if (state.duration > 0) {
                    binding.miniPlayer.progressBar.progress =
                        ((state.progress.toFloat() / state.duration) * 100).toInt()
                }
            } else {
                binding.miniPlayer.root.visibility = View.GONE
            }
        }

        viewModel.error.observe(this) { error ->
            error?.let {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
                viewModel.clearError()
            }
        }
    }
}
