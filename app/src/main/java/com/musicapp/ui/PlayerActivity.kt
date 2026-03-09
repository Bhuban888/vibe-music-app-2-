package com.musicapp.ui

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.SeekBar
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.palette.graphics.Palette
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.musicapp.R
import com.musicapp.databinding.ActivityPlayerBinding
import com.musicapp.viewmodel.MusicViewModel
import java.util.concurrent.TimeUnit

class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private val viewModel: MusicViewModel by viewModels()
    private var player: ExoPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val progressRunnable = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupPlayer()
        setupControls()
        observeViewModel()
    }

    private fun setupPlayer() {
        player = ExoPlayer.Builder(this).build()
        player?.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                viewModel.setPlaying(isPlaying)
                if (isPlaying) handler.post(progressRunnable)
                else handler.removeCallbacks(progressRunnable)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    viewModel.playNext()
                }
            }
        })
    }

    private fun setupControls() {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.btnPlayPause.setOnClickListener {
            if (player?.isPlaying == true) player?.pause()
            else player?.play()
        }

        binding.btnNext.setOnClickListener { viewModel.playNext() }
        binding.btnPrevious.setOnClickListener { viewModel.playPrevious() }

        binding.btnShuffle.setOnClickListener { viewModel.toggleShuffle() }
        binding.btnRepeat.setOnClickListener { viewModel.toggleRepeat() }

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val position = (progress.toFloat() / 100 * (player?.duration ?: 0)).toLong()
                    player?.seekTo(position)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
    }

    private fun observeViewModel() {
        viewModel.playerState.observe(this) { state ->
            val song = state.currentSong ?: return@observe
            binding.tvTitle.text = song.title
            binding.tvArtist.text = song.artist

            binding.btnPlayPause.setImageResource(
                if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
            )

            binding.btnShuffle.alpha = if (state.shuffleEnabled) 1.0f else 0.4f
            binding.btnRepeat.alpha = when (state.repeatMode) {
                0 -> 0.4f; else -> 1.0f
            }
            binding.btnRepeat.setImageResource(
                if (state.repeatMode == 2) R.drawable.ic_repeat_one else R.drawable.ic_repeat
            )

            Glide.with(this)
                .load(song.thumbnailUrl)
                .placeholder(R.drawable.ic_music_note)
                .into(binding.ivAlbumArt)

            // Dynamic background color from album art
            Glide.with(this)
                .asBitmap()
                .load(song.thumbnailUrl)
                .into(object : CustomTarget<android.graphics.Bitmap>() {
                    override fun onResourceReady(resource: android.graphics.Bitmap, transition: Transition<in android.graphics.Bitmap>?) {
                        Palette.from(resource).generate { palette ->
                            val dominantColor = palette?.getDominantColor(getColor(R.color.background_dark))
                                ?: getColor(R.color.background_dark)
                            val darkColor = darkenColor(dominantColor)
                            val gradient = GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(dominantColor, darkColor, getColor(R.color.background_dark))
                            )
                            binding.root.background = gradient
                        }
                    }
                    override fun onLoadCleared(placeholder: android.graphics.drawable.Drawable?) {}
                })
        }

        viewModel.streamUrl.observe(this) { url ->
            url ?: return@observe
            val mediaItem = MediaItem.fromUri(url)
            player?.setMediaItem(mediaItem)
            player?.prepare()
            player?.play()
        }

        viewModel.isLoadingStream.observe(this) { loading ->
            binding.loadingIndicator.visibility =
                if (loading) android.view.View.VISIBLE else android.view.View.GONE
        }
    }

    private fun updateProgress() {
        val duration = player?.duration?.takeIf { it > 0 } ?: return
        val position = player?.currentPosition ?: return
        binding.seekBar.progress = ((position.toFloat() / duration) * 100).toInt()
        binding.tvCurrentTime.text = formatTime(position)
        binding.tvTotalTime.text = formatTime(duration)
        viewModel.updateProgress(position, duration)
    }

    private fun formatTime(ms: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return String.format("%d:%02d", minutes, seconds)
    }

    private fun darkenColor(color: Int): Int {
        val factor = 0.4f
        val a = android.graphics.Color.alpha(color)
        val r = (android.graphics.Color.red(color) * factor).toInt()
        val g = (android.graphics.Color.green(color) * factor).toInt()
        val b = (android.graphics.Color.blue(color) * factor).toInt()
        return android.graphics.Color.argb(a, r, g, b)
    }

    override fun onDestroy() {
        handler.removeCallbacks(progressRunnable)
        player?.release()
        super.onDestroy()
    }
}
