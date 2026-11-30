package com.cashmemer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.cashmemer.R

/** Short spooky sound effects and the optional Halloween background track. */
object AppSounds {
    enum class Kind(val resId: Int) {
        WHOOSH(R.raw.ghost_whoosh),
        STING(R.raw.scare_sting),
        CHIME(R.raw.bat_chime),
    }

    @Volatile
    var enabled: Boolean = true

    private var pool: SoundPool? = null
    private val ids = mutableMapOf<Kind, Int>()
    private val loadedIds = mutableSetOf<Int>()
    private val pendingIds = mutableSetOf<Int>()

    /** Background track; kept prepared while the Activity is alive and looped at a low level. */
    private var music: MediaPlayer? = null

    private val musicAttributes: AudioAttributes
        get() = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

    @Synchronized
    fun startMusic(context: Context) {
        if (!enabled) return

        val player = music ?: runCatching {
            MediaPlayer.create(
                context.applicationContext,
                R.raw.the_cellar_stairs,
                musicAttributes,
                0,
            ) ?: MediaPlayer.create(context.applicationContext, R.raw.the_cellar_stairs)
        }.getOrNull()?.also { created ->
            created.isLooping = true
            created.setVolume(0.65f, 0.65f)
            created.setOnErrorListener { failed, _, _ ->
                synchronized(this) {
                    if (music === failed) music = null
                }
                runCatching { failed.release() }
                true
            }
            music = created
        } ?: return

        // startMusic may run after onResume or while the Activity is already resumed.
        runCatching {
            if (!player.isPlaying) player.start()
        }.onFailure {
            if (music === player) music = null
            runCatching { player.release() }
        }
    }

    @Synchronized
    fun pauseMusic() {
        val player = music ?: return
        runCatching {
            if (player.isPlaying) player.pause()
        }
    }

    @Synchronized
    fun resumeMusic() {
        if (!enabled) return
        val player = music ?: return
        runCatching {
            if (!player.isPlaying) player.start()
        }.onFailure {
            if (music === player) music = null
            runCatching { player.release() }
        }
    }

    @Synchronized
    fun stopMusic() {
        val player = music
        music = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
    }

    fun play(context: Context, kind: Kind) {
        if (!enabled) return
        val current = pool ?: createPool(context).also { pool = it }
        ids[kind]?.let { id ->
            synchronized(this) {
                if (id in loadedIds) current.play(id, 0.8f, 0.8f, 1, 0, 1f)
                else pendingIds.add(id)
            }
        }
    }

    private fun createPool(context: Context): SoundPool {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build()
        loadedIds.clear()
        pendingIds.clear()
        created.setOnLoadCompleteListener { soundPool, sampleId, status ->
            synchronized(this) {
                if (status == 0) {
                    loadedIds.add(sampleId)
                    if (pendingIds.remove(sampleId)) soundPool.play(sampleId, 0.8f, 0.8f, 1, 0, 1f)
                }
            }
        }
        Kind.values().forEach { kind ->
            ids[kind] = created.load(context.applicationContext, kind.resId, 1)
        }
        return created
    }
}
