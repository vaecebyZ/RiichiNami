package sbs.sanka.riichinami.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.annotation.RawRes
import sbs.sanka.riichinami.R

enum class BgmTrack(@param:RawRes val resId: Int) {
    GAME_1(R.raw.bgm_game1),
    GAME_2(R.raw.bgm_game2),
    LIQI_1(R.raw.bgm_liqi1),
    LIQI_2(R.raw.bgm_liqi2),
}

class RiichiAudioManager(context: Context) {
    private val appContext = context.applicationContext

    private var bgmPlayer: MediaPlayer? = null
    private var ronPlayer: MediaPlayer? = null
    private var currentTrack: BgmTrack? = null
    private var currentGameIndex: Int = 1 // 1 -> bgm_game1, 2 -> bgm_game2 (1-2-1-2 循环)
    private var isPausedByLifecycle = false
    private var isMusicEnabled = true

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .build()

    private val voiceSoundIds: IntArray = intArrayOf(
        soundPool.load(appContext, R.raw.sfx_rich_0, 1),
        soundPool.load(appContext, R.raw.sfx_rich_1, 1),
        soundPool.load(appContext, R.raw.sfx_rich_2, 1),
        soundPool.load(appContext, R.raw.sfx_rich_3, 1),
    )

    private val diceSoundId: Int = soundPool.load(appContext, R.raw.sfx_dice, 1)
    private val shuffleSoundId: Int = soundPool.load(appContext, R.raw.sfx_mahjong_shuffle, 1)
    private val tileFlipSoundId: Int = soundPool.load(appContext, R.raw.sfx_tile_flip, 1)
    private val slamCrackSoundId: Int = soundPool.load(appContext, R.raw.sfx_slam_crack, 1)

    private val ronResIds: IntArray = intArrayOf(
        R.raw.sfx_ron_0,
        R.raw.sfx_ron_1,
        R.raw.sfx_ron_2,
        R.raw.sfx_ron_3,
    )

    private val topResIds: IntArray = intArrayOf(
        R.raw.sfx_top_ron0,
        R.raw.sfx_top_ron1,
        R.raw.sfx_top_ron2,
        R.raw.sfx_top_ron3,
    )

    fun targetTrackForRiichiCount(riichiCount: Int): BgmTrack = when {
        riichiCount <= 0 -> if (currentGameIndex == 1) BgmTrack.GAME_1 else BgmTrack.GAME_2
        riichiCount % 2 == 1 -> BgmTrack.LIQI_1
        else -> BgmTrack.LIQI_2
    }

    fun updateBgm(riichiCount: Int, enabled: Boolean) {
        isMusicEnabled = enabled
        if (!enabled) {
            stopBgm()
            return
        }
        if (riichiCount <= 0 && (currentTrack == BgmTrack.GAME_1 || currentTrack == BgmTrack.GAME_2) && bgmPlayer != null) {
            if (!bgmPlayer!!.isPlaying && !isPausedByLifecycle) {
                bgmPlayer?.start()
            }
            return
        }
        val target = targetTrackForRiichiCount(riichiCount)
        if (target == currentTrack && bgmPlayer != null) {
            if (!bgmPlayer!!.isPlaying && !isPausedByLifecycle) {
                bgmPlayer?.start()
            }
            return
        }
        startBgmTrack(target)
    }

    private fun startBgmTrack(track: BgmTrack) {
        stopBgm()
        val player = MediaPlayer.create(appContext, track.resId) ?: return
        val isNormalGameTrack = track == BgmTrack.GAME_1 || track == BgmTrack.GAME_2
        player.isLooping = !isNormalGameTrack
        player.setVolume(0.75f, 0.75f)
        if (isNormalGameTrack) {
            player.setOnCompletionListener {
                if (!isMusicEnabled || isPausedByLifecycle) return@setOnCompletionListener
                currentGameIndex = if (track == BgmTrack.GAME_1) 2 else 1
                val next = if (currentGameIndex == 1) BgmTrack.GAME_1 else BgmTrack.GAME_2
                startBgmTrack(next)
            }
        }
        if (!isPausedByLifecycle) {
            player.start()
        }
        bgmPlayer = player
        currentTrack = track
    }

    fun playRiichiVoice(voiceIndex: Int, enabled: Boolean) {
        if (!enabled) return
        val soundId = voiceSoundIds.getOrNull(voiceIndex.coerceIn(0, voiceSoundIds.lastIndex)) ?: return
        soundPool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f)
    }

    fun playDiceRoll(enabled: Boolean) {
        if (!enabled) return
        soundPool.play(diceSoundId, 0.95f, 0.95f, 1, 0, 1.0f)
    }

    fun playTileShuffle(enabled: Boolean) {
        if (!enabled) return
        soundPool.play(shuffleSoundId, 0.95f, 0.95f, 1, 0, 1.0f)
    }

    fun playTileFlip(enabled: Boolean) {
        if (!enabled) return
        soundPool.play(tileFlipSoundId, 0.95f, 0.95f, 1, 0, 1.0f)
    }

    fun playSlamCrack(enabled: Boolean) {
        if (!enabled) return
        soundPool.play(slamCrackSoundId, 1.0f, 1.0f, 1, 0, 1.0f)
    }

    fun playRonVoice(voiceIndex: Int, enabled: Boolean, onComplete: () -> Unit) {
        playVoiceFromRes(ronResIds, voiceIndex, enabled, onComplete)
    }

    fun playTopVoice(voiceIndex: Int, enabled: Boolean, onComplete: () -> Unit) {
        playVoiceFromRes(topResIds, voiceIndex, enabled, onComplete)
    }

    private fun playVoiceFromRes(
        resArray: IntArray,
        voiceIndex: Int,
        enabled: Boolean,
        onComplete: () -> Unit,
    ) {
        if (!enabled) {
            onComplete()
            return
        }
        val resId = resArray.getOrNull(voiceIndex.coerceIn(0, resArray.lastIndex))
        if (resId == null) {
            onComplete()
            return
        }
        stopRonVoice()
        val player = MediaPlayer.create(appContext, resId)
        if (player == null) {
            onComplete()
            return
        }
        ronPlayer = player
        player.setOnCompletionListener { mp ->
            mp.release()
            if (ronPlayer === mp) ronPlayer = null
            onComplete()
        }
        player.setOnErrorListener { mp, _, _ ->
            mp.release()
            if (ronPlayer === mp) ronPlayer = null
            onComplete()
            true
        }
        player.start()
    }

    private fun stopRonVoice() {
        try {
            if (ronPlayer?.isPlaying == true) {
                ronPlayer?.stop()
            }
        } catch (_: IllegalStateException) {
        }
        ronPlayer?.release()
        ronPlayer = null
    }

    fun onPause() {
        isPausedByLifecycle = true
        if (bgmPlayer?.isPlaying == true) {
            bgmPlayer?.pause()
        }
    }

    fun onResume(riichiCount: Int, enabled: Boolean) {
        isPausedByLifecycle = false
        updateBgm(riichiCount, enabled)
    }

    private fun stopBgm() {
        try {
            if (bgmPlayer?.isPlaying == true) {
                bgmPlayer?.stop()
            }
        } catch (_: IllegalStateException) {
        }
        bgmPlayer?.release()
        bgmPlayer = null
        currentTrack = null
    }

    fun release() {
        stopBgm()
        stopRonVoice()
        soundPool.release()
    }
}
