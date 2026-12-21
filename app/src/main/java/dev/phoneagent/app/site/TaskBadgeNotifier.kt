package dev.phoneagent.app.site

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.phoneagent.app.MainActivity
import dev.phoneagent.app.R

/** A silent notification supplies the launcher badge on launchers that support it. */
object TaskBadgeNotifier {
    private const val CHANNEL = "new_tasks_badge"
    private const val ID = 8101

    fun sync(context: Context, count: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "新任务提醒", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(true)
                setSound(null, null)
                enableVibration(false)
            },
        )
        if (count <= 0 || SiteConfigStore(context).load() == null ||
            PrefsSessionStore(context).load() == null
        ) {
            manager.cancel(ID)
            sendVivoBadge(context, 0)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (!manager.areNotificationsEnabled()) return

        val open = PendingIntent.getActivity(
            context, ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("from_task_badge", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_newtasks)
            .setContentTitle("妄想天使后援会-应援绳网")
            .setContentText("有 $count 个新任务，点开查看")
            .setNumber(count)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .build()
        // Permission can be revoked between the check and notify.
        try {
            manager.notify(ID, notification)
        } catch (_: SecurityException) {
            // The in-app badge remains available without notification permission.
        }
        sendVivoBadge(context, count)
    }

    /**
     * vivo/Funtouch 的桌面角标：声明了 BADGE_ICON 权限、并在系统里打开「桌面图标角标」后，
     * 还要发这个私有广播桌面才会改数字（通知本身不会自动带角标）。旧版 action 也一并发。
     */
    private fun sendVivoBadge(context: Context, count: Int) {
        val n = count.coerceIn(0, 99)
        val cls = context.packageName + ".MainActivity"
        runCatching {
            val legacy = Intent("launcher.action.CHANGE_APPLICATION_NOTIFICATION_NUM")
                .putExtra("packageName", context.packageName)
                .putExtra("className", cls)
                .putExtra("notificationNum", n)
                .addFlags(0x01000000) // Intent.FLAG_RECEIVER_INCLUDE_BACKGROUND (hidden constant)
            context.sendBroadcast(legacy)
            val older = Intent("launcher.action.CHANGE_APPLICATION_NOTE_COUNT")
                .putExtra("package", context.packageName)
                .putExtra("class", cls)
                .putExtra("count", n)
                .addFlags(0x01000000)
            context.sendBroadcast(older)
        }
    }
}
