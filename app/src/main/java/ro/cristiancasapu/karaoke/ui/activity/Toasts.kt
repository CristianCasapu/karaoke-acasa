package ro.cristiancasapu.karaoke.ui.activity

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import ro.cristiancasapu.karaoke.R
import ro.cristiancasapu.karaoke.ui.TOUCH

/** The result of an operation, large (≥ 18 sp, buttons ≥ 56 dp), shown for 6 s by the host. */
@Composable
fun DoneToast(d: Done, onAction: (DoneAction) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (d.ok) colors.inverseSurface else colors.errorContainer,
        contentColor = if (d.ok) colors.inverseOnSurface else colors.onErrorContainer,
        shadowElevation = 6.dp,
        modifier = Modifier.widthIn(max = 720.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(d.message, fontSize = 18.sp, modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp))
            d.action?.let { a ->
                TextButton(onClick = { onAction(a); onDismiss() }, modifier = Modifier.heightIn(min = TOUCH)) {
                    Text(stringResource(R.string.activity_report), fontSize = 18.sp, color = if (d.ok) colors.inversePrimary else colors.onErrorContainer)
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TOUCH)) {
                Text(stringResource(R.string.ok), fontSize = 18.sp, color = if (d.ok) colors.inversePrimary else colors.onErrorContainer)
            }
        }
    }
}

/** The same result when the app is not on screen (spec 5.9). */
object BackgroundNotifier {
    private const val CHANNEL = "activitate"
    private const val ID = 4201

    fun post(ctx: Context, d: Done) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.activity_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
            PendingIntent.getActivity(ctx, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(ctx.getString(R.string.app_name))
            .setContentText(d.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(d.message))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(ID + d.kind.ordinal, n) }
    }
}
