package app.repeatreader

import android.app.*
import android.content.Intent
import android.media.*
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
}

class PlayerService : Service() {
    companion object {
        var status = "Ready"
        var rate = 1f
        var applyRate: (() -> Unit)? = null
        var listener: (() -> Unit)? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null
    private var key = ""
    private var gen = 0
    private var total = 0
    private var done = 0
    private var gapMs = 0L
    private var gapEnd = 0L
    private var gapLeft = 0L
    private var paused = false
    private var speed = 1f
    private var pitch = 1f
    private var generating = false
    private var inGap = false
    private lateinit var session: MediaSession
    private lateinit var wake: PowerManager.WakeLock
    private val file get() = File(cacheDir, "tts.wav")
    private val next = Runnable { inGap = false; playOnce() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "repeatreader:loop")
        wake.setReferenceCounted(false)
        session = MediaSession(this, "RepeatReader")
        session.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = resume()
            override fun onPause() = pause()
            override fun onStop() = finish("Stopped")
            override fun onCustomAction(action: String, extras: Bundle?) = finish("Stopped")
        })
        session.isActive = true
        applyRate = { if (player?.isPlaying == true) setRate() }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("play", "Playback", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.action) {
            "play" -> start(i)
            "pause" -> pause()
            "resume" -> resume()
            else -> finish("Stopped")
        }
        return START_NOT_STICKY
    }

    private fun start(i: Intent) {
        reset()
        val text = i.getStringExtra("text").orEmpty()
        val engine = i.getStringExtra("engine").orEmpty()
        val voice = i.getStringExtra("voice").orEmpty()
        total = i.getIntExtra("count", 0)
        gapMs = i.getLongExtra("gap", 0)
        speed = i.getFloatExtra("speed", 1f)
        pitch = i.getFloatExtra("pitch", 1f)
        done = 0
        update("Generating...")
        val newKey = "$engine|$voice|$speed|$pitch|$text"
        if (newKey == key && file.length() > 44) return load()
        key = ""
        file.delete()
        generating = true
        val my = gen
        tts = TextToSpeech(this, { result ->
            handler.post { if (my == gen) synth(result, text, voice, newKey, my) }
        }, engine)
    }

    private fun synth(result: Int, text: String, voice: String, newKey: String, my: Int) {
        val t = tts ?: return
        if (result != TextToSpeech.SUCCESS) return finish("Error: the TTS engine failed to start")
        if (voice.startsWith("lang:")) {
            if (t.setLanguage(Locale.forLanguageTag(voice.drop(5))) < 0)
                return finish("Error: the engine does not support this language")
        } else if (voice.isNotEmpty()) {
            val v = t.voices?.firstOrNull { it.name == voice }
                ?: return finish("Error: the selected voice was not found")
            t.voice = v
        }
        t.setSpeechRate(speed)
        t.setPitch(pitch)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                handler.post {
                    if (my != gen) return@post
                    generating = false
                    if (file.length() <= 44) return@post finish("Error: the generated audio is empty")
                    key = newKey
                    tts?.shutdown()
                    tts = null
                    load()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                handler.post { if (my == gen) finish("Error: audio generation failed") }
            }
        })
        if (t.synthesizeToFile(text, Bundle(), file, "u$my") != TextToSpeech.SUCCESS)
            finish("Error: could not start audio generation")
    }

    private fun load() {
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                setDataSource(file.path)
                prepare()
                setOnCompletionListener { completed() }
                setOnErrorListener { _, _, _ -> finish("Error: audio playback failed"); true }
            }
        } catch (e: Exception) {
            key = ""
            return finish("Error: ${e.message}")
        }
        if (paused) { wake.release(); update("Paused") } else playOnce()
    }

    private fun progress() = "${done + 1} / ${if (total == 0) "∞" else total.toString()}"

    private fun playOnce() {
        val p = player ?: return
        wake.acquire()
        p.start()
        setRate()
        update(progress())
    }

    private fun setRate() {
        val p = player ?: return
        runCatching { p.playbackParams = p.playbackParams.setSpeed(rate) }
    }

    private fun completed() {
        done++
        if (total != 0 && done >= total) return finish("Done: $done / $total")
        inGap = true
        schedule(gapMs)
        update("Wait... $done / ${if (total == 0) "∞" else total.toString()}")
    }

    private fun schedule(ms: Long) {
        gapEnd = SystemClock.uptimeMillis() + ms
        handler.postDelayed(next, ms)
    }

    private fun pause() {
        if (paused || (player == null && !generating)) return
        paused = true
        if (inGap) {
            handler.removeCallbacks(next)
            gapLeft = (gapEnd - SystemClock.uptimeMillis()).coerceAtLeast(0)
        } else if (player?.isPlaying == true) player?.pause()
        if (!generating) wake.release()
        update("Paused")
    }

    private fun resume() {
        if (!paused) return
        paused = false
        when {
            generating -> update("Generating...")
            inGap -> { wake.acquire(); schedule(gapLeft); update("Wait...") }
            else -> playOnce()
        }
    }

    private fun reset() {
        gen++
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        paused = false
        inGap = false
        generating = false
        if (wake.isHeld) wake.release()
    }

    private fun finish(message: String) {
        reset()
        status = message
        listener?.invoke()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun action(name: String, label: String, icon: Int) = Notification.Action.Builder(
        android.graphics.drawable.Icon.createWithResource(this, icon), label,
        PendingIntent.getService(this, name.hashCode(),
            Intent(this, PlayerService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE)
    ).build()

    private fun update(message: String) {
        status = message
        listener?.invoke()
        if (generating) wake.acquire()
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP)
            .addCustomAction("stop", "Stop", android.R.drawable.ic_menu_close_clear_cancel)
            .setState(if (paused) PlaybackState.STATE_PAUSED else PlaybackState.STATE_PLAYING,
                PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build())
        val n = Notification.Builder(this, "play")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Repeat Reader").setContentText(message)
            .setContentIntent(PendingIntent.getActivity(this, 0,
                Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(if (paused) action("resume", "Play", android.R.drawable.ic_media_play)
                else action("pause", "Pause", android.R.drawable.ic_media_pause))
            .addAction(action("stop", "Stop", android.R.drawable.ic_menu_close_clear_cancel))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken)
                .setShowActionsInCompactView(0, 1))
            .setOngoing(true).build()
        startForeground(1, n)
    }

    override fun onDestroy() {
        applyRate = null
        reset()
        session.release()
        super.onDestroy()
    }
}
