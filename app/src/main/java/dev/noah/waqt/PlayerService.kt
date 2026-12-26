package dev.noah.waqt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/**
 * The recording, playing natively and outliving the screen.
 *
 * A foreground service with a MediaPlayer, so the sound carries on with the
 * phone in a pocket, and the place it stopped is written down as it goes.
 */
class PlayerService : Service() {

    private var player: MediaPlayer? = null
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var slug = ""
    private var title = ""
    private var marks: List<Mark> = emptyList()
    private var lastSave = 0L

    private val tick = object : Runnable {
        override fun run() {
            val p = player ?: return
            if (p.isPlaying()) {
                val now = System.currentTimeMillis()
                if (now - lastSave > 4000) {
                    lastSave = now
                    Prefs.saveAudio(this@PlayerService, slug, p.currentPosition)
                    state()
                }
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        current = this
        channel()
        session = MediaSession(this, "waqt").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSeekTo(pos: Long) = seek(pos)
                override fun onStop() = stopSelf()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_OPEN -> open(
                intent.getStringExtra(EXTRA_SLUG) ?: "",
                intent.getStringExtra(EXTRA_URL) ?: "",
                intent.getStringExtra(EXTRA_TITLE) ?: "",
                intent.getLongExtra(EXTRA_AT, -1L)
            )
            ACTION_TOGGLE -> if (isPlaying()) pause() else resume()
            ACTION_PAUSE -> pause()
            ACTION_PLAY -> resume()
        }
        return START_STICKY
    }

    private fun open(slug: String, url: String, title: String, at: Long) {
        this.slug = slug
        this.title = title
        Library.bundled(this)
        this.marks = Library.find(slug)?.marks ?: emptyList()
        player?.release()
        val p = MediaPlayer()
        p.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        try {
            p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
        } catch (e: Exception) {
            // a phone that refuses the wake lock still plays while it is awake
        }
        p.setDataSource(url)
        p.setOnPreparedListener {
            val start = if (at >= 0) at else Prefs.audio(this, slug)
            if (start > 0) it.seekTo(start.toInt())
            it.start()
            started()
        }
        p.setOnCompletionListener {
            Prefs.saveAudio(this, slug, 0)
            state()
            notifyNow()
        }
        p.setOnErrorListener { _, _, _ ->
            stopSelf()
            true
        }
        player = p
        p.prepareAsync()
        started()
    }

    private fun started() {
        val n = build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(ID, n)
        }
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    fun isPlaying(): Boolean = player?.isPlaying() == true

    fun position(): Int = try {
        player?.currentPosition ?: 0
    } catch (e: Exception) {
        0
    }

    fun duration(): Int = try {
        player?.duration ?: 0
    } catch (e: Exception) {
        0
    }

    fun playTitle(): String = title

    fun playMarks(): List<Mark> = marks

    fun playSlug(): String = slug

    fun pause() {
        player?.let {
            if (it.isPlaying()) it.pause()
            Prefs.saveAudio(this, slug, it.currentPosition)
        }
        state()
        notifyNow()
    }

    fun resume() {
        player?.let {
            if (!it.isPlaying()) it.start()
        }
        state()
        notifyNow()
    }

    fun seek(to: Long) {
        player?.seekTo(to.toInt())
        state()
        notifyNow()
    }

    private fun state() {
        val p = player ?: return
        val playing = p.isPlaying()
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_STOP)
                .setState(
                    if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    p.currentPosition.toLong(), 1f
                )
                .build()
        )
        session?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Waqt")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration().toLong())
                .build()
        )
    }

    private fun channel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(CHANNEL, "Playback", NotificationManager.IMPORTANCE_LOW)
            c.setShowBadge(false)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(c)
        }
    }

    private fun build(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, PlayerActivity::class.java).putExtra(PlayerActivity.SLUG, slug),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggle = PendingIntent.getService(
            this, 1, Intent(this, PlayerService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val chapter = marks.getOrNull(chapterAt(position()))
        return Notification.Builder(this, CHANNEL)
            .setContentTitle(title)
            .setContentText(chapter?.title ?: "Playing")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(open)
            .setOngoing(isPlaying())
            .addAction(
                if (isPlaying()) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying()) "Pause" else "Play", toggle
            )
            .build()
    }

    private fun notifyNow() {
        try {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .notify(ID, build())
        } catch (e: Exception) {
            // a notification we cannot post is not a reason to stop the sound
        }
    }

    fun chapterAt(ms: Int): Int {
        if (marks.isEmpty()) return 0
        var found = 0
        for (i in marks.indices) {
            if (ms / 1000 >= marks[i].start) found = i
        }
        return found
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        player?.let {
            Prefs.saveAudio(this, slug, it.currentPosition)
            it.release()
        }
        player = null
        session?.release()
        session = null
        current = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_OPEN = "dev.noah.waqt.OPEN"
        const val ACTION_TOGGLE = "dev.noah.waqt.TOGGLE"
        const val ACTION_PLAY = "dev.noah.waqt.PLAY"
        const val ACTION_PAUSE = "dev.noah.waqt.PAUSE"
        const val EXTRA_SLUG = "slug"
        const val EXTRA_URL = "url"
        const val EXTRA_TITLE = "title"
        const val EXTRA_AT = "at"
        private const val CHANNEL = "playback"
        private const val ID = 41

        @Volatile
        var current: PlayerService? = null
    }
}
