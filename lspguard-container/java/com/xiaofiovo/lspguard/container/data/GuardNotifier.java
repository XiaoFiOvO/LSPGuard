package com.xiaofiovo.lspguard.container.data;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.core.CrashRecord;
import com.xiaofiovo.lspguard.container.ui.MainActivity;
import com.xiaofiovo.lspguard.container.ui.Ui;

public final class GuardNotifier {

    private static final String CHANNEL_ID = "guard_alerts";
    private static final long NOTIFY_COOLDOWN_MS = 5000L;
    private static long sLastNotifyTime;

    private GuardNotifier() {
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
            context.getString(R.string.notify_channel_name),
            NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(context.getString(R.string.notify_channel_desc));
        channel.enableVibration(true);
        manager.createNotificationChannel(channel);
    }

    public static void notify(Context context, CrashRecord record, long recordId) {
        if (context == null || record == null) {
            return;
        }
        long now = System.currentTimeMillis();
        synchronized (GuardNotifier.class) {
            if (now - sLastNotifyTime < NOTIFY_COOLDOWN_MS) {
                return;
            }
            sLastNotifyTime = now;
        }
        try {
            ensureChannel(context);
            NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) {
                return;
            }
            Intent intent = new Intent(context, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pending = PendingIntent.getActivity(context, 0, intent, flags);

            String type = Ui.typeLabel(context, record.type);
            String app = Ui.appName(context, record.packageName);
            String title = context.getString(R.string.notify_title, type, app);
            String text = context.getString(R.string.notify_text, record.packageName,
                Ui.shortText(record.message, 120));

            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
            builder.setSmallIcon(R.drawable.ic_stat_shield)
                .setContentTitle(title)
                .setContentText(text)
                .setSubText(record.packageName)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setDefaults(Notification.DEFAULT_ALL)
                .setCategory(Notification.CATEGORY_ERROR)
                .setWhen(record.time);
            try {
                builder.setColor(context.getColor(R.color.primary));
            } catch (Throwable ignored) {
            }
            android.graphics.Bitmap largeIcon = Ui.drawableToBitmap(
                Ui.appIcon(context, record.packageName));
            if (largeIcon != null) {
                builder.setLargeIcon(largeIcon);
            }

            int notificationId = (int) (recordId != 0 ? recordId : record.time);
            manager.notify(notificationId, builder.build());
        } catch (Throwable ignored) {
        }
    }
}
