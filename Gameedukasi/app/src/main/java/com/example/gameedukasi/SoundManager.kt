package com.example.gameedukasi

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool

object SoundManager {
    private var bgmPlayer: MediaPlayer? = null
    private var soundPool: SoundPool? = null
    private var sfxClickId = 0
    private var sfxJumpId = 0
    private var sfxDoorId = 0
    private var sfxSuccessId = 0
    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        val appContext = context.applicationContext

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(audioAttributes)
            .build()

        // Pastikan file-file ini ada di folder res/raw/
        sfxClickId = loadRawSafe(appContext, "sfx_click")
        sfxJumpId = loadRawSafe(appContext, "sfx_jump")
        sfxDoorId = loadRawSafe(appContext, "sfx_door")
        sfxSuccessId = loadRawSafe(appContext, "sfx_success")

        isInitialized = true
    }

    private fun loadRawSafe(context: Context, resName: String): Int {
        val resId = context.resources.getIdentifier(resName, "raw", context.packageName)
        return if (resId != 0) soundPool?.load(context, resId, 1) ?: 0 else 0
    }

    fun startBgm(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
        val isMusicOn = prefs.getBoolean("MUSIC_ENABLED", true)
        val volume = prefs.getInt("MUSIC_VOLUME", 80) / 100f

        if (!isMusicOn) {
            stopBgm()
            return
        }

        if (bgmPlayer == null) {
            val bgmResId = appContext.resources.getIdentifier("bgm_campus", "raw", appContext.packageName)
            if (bgmResId != 0) {
                bgmPlayer = MediaPlayer.create(appContext, bgmResId)?.apply {
                    isLooping = true
                    setVolume(volume, volume)
                    start()
                }
            }
        } else {
            bgmPlayer?.setVolume(volume, volume)
            if (bgmPlayer?.isPlaying == false) {
                bgmPlayer?.start()
            }
        }
    }

    fun updateBgmSettings(context: Context) {
        val prefs = context.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
        val isMusicOn = prefs.getBoolean("MUSIC_ENABLED", true)
        val volume = prefs.getInt("MUSIC_VOLUME", 80) / 100f

        if (!isMusicOn) {
            bgmPlayer?.pause()
        } else {
            if (bgmPlayer == null) {
                startBgm(context)
            } else {
                bgmPlayer?.setVolume(volume, volume)
                if (bgmPlayer?.isPlaying == false) bgmPlayer?.start()
            }
        }
    }

    fun pauseBgm() {
        if (bgmPlayer?.isPlaying == true) {
            bgmPlayer?.pause()
        }
    }

    fun stopBgm() {
        bgmPlayer?.stop()
        bgmPlayer?.release()
        bgmPlayer = null
    }

    fun playSfx(context: Context, type: SfxType) {
        init(context)
        val prefs = context.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
        val isSfxOn = prefs.getBoolean("SFX_ENABLED", true)
        if (!isSfxOn) return

        val volume = prefs.getInt("SFX_VOLUME", 85) / 100f
        val soundId = when (type) {
            SfxType.CLICK -> sfxClickId
            SfxType.JUMP -> sfxJumpId
            SfxType.DOOR -> sfxDoorId
            SfxType.SUCCESS -> sfxSuccessId
        }
        if (soundId != 0) {
            soundPool?.play(soundId, volume, volume, 1, 0, 1.0f)
        }
    }

    enum class SfxType {
        CLICK, JUMP, DOOR, SUCCESS
    }
}