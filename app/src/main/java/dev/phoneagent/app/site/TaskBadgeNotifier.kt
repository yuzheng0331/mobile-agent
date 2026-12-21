package dev.phoneagent.app.site

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.phoneagent.app.MainActivity
import dev.phoneagent.app.R

/** A silent notification supplies the launcher badge on launchers that support it. */
object TaskBadgeNotifier {
    private const val CHANNEL = "new_tasks_badge"
    private const val ID = 8101
    private const val ALERT_CHANNEL = "new_tasks_alert_high"
    private const val ALERT_ID = 8102

    fun sync(context: Context, count: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "新任务提醒", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(true)
                setSound(null, null)
                enableVibration(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(ALERT_CHANNEL, "新任务提醒（悬浮）", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(false)
                enableVibration(true)
            },
        )
        if (count <= 0 || SiteConfigStore(context).load() == null ||
            PrefsSessionStore(context).load() == null
        ) {
            manager.cancel(ID)
            manager.cancel(ALERT_ID)
            context.getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE).edit().remove(ALERT_IDS).apply()
            sendVivoBadge(context, 0)
            sendOppoBadge(context, 0)
            sendHuaweiBadge(context, 0)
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
        // 小米：通知里塞 MIUI 的 messageCount（反射；非 MIUI 上字段不存在，忽略）。
        runCatching {
            val field = notification.javaClass.getDeclaredField("extraNotification")
            field.isAccessible = true
            val extra = field.get(notification)
            val set = extra.javaClass.getDeclaredMethod("setMessageCount", Int::class.javaPrimitiveType)
            set.isAccessible = true
            set.invoke(extra, count)
        }
        // Permission can be revoked between the check and notify.
        try {
            manager.notify(ID, notification)
        } catch (_: SecurityException) {
            // The in-app badge remains available without notification permission.
        }
        sendVivoBadge(context, count)
        sendOppoBadge(context, count)
        sendHuaweiBadge(context, count)

        // 有新 active 任务时再发一条会响/振动的通知（只在出现新的 pending id 时），角标通道保持静默。
        val pending = TaskBadgeStore(context).load().pendingIds
        val alertPrefs = context.getSharedPreferences(ALERT_PREFS, Context.MODE_PRIVATE)
        val alerted = alertPrefs.getStringSet(ALERT_IDS, null)?.toSet().orEmpty()
        if (pending.any { it !in alerted }) {
            val alert = NotificationCompat.Builder(context, ALERT_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_newtasks)
                .setContentTitle("有新任务了")
                .setContentText("有 $count 个新任务，点开查看")
                .setAutoCancel(true)
                .setShowWhen(true)
                .setContentIntent(open)
                .build()
            try {
                manager.notify(ALERT_ID, alert)
                alertPrefs.edit().putStringSet(ALERT_IDS, HashSet(pending)).apply()
            } catch (_: SecurityException) {
            }
        }
    }

    private const val ALERT_PREFS = "task_alert_alerted"
    private const val ALERT_IDS = "ids"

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

    /** OPPO/ColorOS 老版私有角标广播（新系统可能已拦，尽力而为）。 */
    private fun sendOppoBadge(context: Context, count: Int) {
        val n = count.coerceIn(0, 99)
        runCatching {
            val intent = Intent("com.oppo.unsettledevent").apply {
                putExtra("packageName", context.packageName)
                putExtra("number", n)
                putExtra("upgradeNumber", n)
                putExtra("appName", "妄想天使后援会-应援绳网")
            }
            context.sendBroadcast(intent)
        }
        runCatching {
            val intent = Intent("com.oppo.unsettledevent").apply {
                putExtra("pakeageName", context.packageName)
                putExtra("number", n)
            }
            context.sendBroadcast(intent)
        }
    }

    /** 华为/荣耀：ContentProvider 写角标（需 CHANGE_BADGE 权限；不存在就失败忽略）。 */
    private fun sendHuaweiBadge(context: Context, count: Int) {
        val n = count.coerceIn(0, 99)
        val extra = Bundle().apply {
            putString("package", context.packageName)
            putString("class", context.packageName + ".MainActivity")
            putInt("badgenumber", n)
        }
        for (authority in listOf(
            "content://com.huawei.android.launcher.settings/badge/",
            "content://com.hihonor.android.launcher.settings/badge/",
        )) {
            runCatching {
                context.contentResolver.call(Uri.parse(authority), "change_badge", null, extra)
            }
        }
    }
}
