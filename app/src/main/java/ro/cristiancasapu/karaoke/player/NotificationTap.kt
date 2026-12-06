package ro.cristiancasapu.karaoke.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ro.cristiancasapu.karaoke.MainActivity

/** Tapping the playback notification brings back the running app (single task), full screen, on the player. */
object NotificationTap {
    const val ACTION = "ro.cristiancasapu.karaoke.OPEN_PLAYER"

    fun intent(context: Context): Intent = Intent(context, MainActivity::class.java)
        .setAction(ACTION)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun pending(context: Context): PendingIntent =
        PendingIntent.getActivity(context, 0, intent(context), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun opensPlayer(intent: Intent?): Boolean = intent?.action == ACTION
}
