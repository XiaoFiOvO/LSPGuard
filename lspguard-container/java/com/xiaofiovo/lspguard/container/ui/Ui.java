package com.xiaofiovo.lspguard.container.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.Toast;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.container.ContainerApp;
import com.xiaofiovo.lspguard.container.container.ContainerManager;
import com.xiaofiovo.lspguard.container.core.GuardType;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class Ui {

    private Ui() {
    }

    public static String appName(Context context, String packageName) {
        try {
            ContainerApp app = ContainerManager.get(context).find(packageName);
            if (app != null) {
                return app.displayName();
            }
        } catch (Throwable ignored) {
        }
        try {
            PackageManager pm = context.getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(packageName, 0);
            return pm.getApplicationLabel(info).toString();
        } catch (Throwable t) {
            return packageName == null ? context.getString(R.string.unknown_app) : packageName;
        }
    }

    public static Drawable appIcon(Context context, String packageName) {
        try {
            ContainerApp app = ContainerManager.get(context).find(packageName);
            if (app != null && app.iconPath != null) {
                Bitmap bitmap = BitmapFactory.decodeFile(app.iconPath);
                if (bitmap != null) {
                    return new BitmapDrawable(context.getResources(), bitmap);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Drawable drawable = context.getPackageManager().getApplicationIcon(packageName);
            if (drawable != null) {
                return drawable;
            }
        } catch (Throwable ignored) {
        }
        return context.getDrawable(R.drawable.ic_app_placeholder);
    }

    public static String time(long time) {
        if (time <= 0) {
            return "";
        }
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(time);
        Calendar now = Calendar.getInstance();
        boolean sameDay = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
            && target.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
        boolean sameYear = target.get(Calendar.YEAR) == now.get(Calendar.YEAR);
        String pattern;
        if (sameDay) {
            pattern = "HH:mm";
        } else if (sameYear) {
            pattern = "MM-dd HH:mm";
        } else {
            pattern = "yyyy-MM-dd";
        }
        return new SimpleDateFormat(pattern, Locale.CHINA).format(new Date(time));
    }

    public static String typeLabel(Context context, String type) {
        if (GuardType.CRASH.equals(type)) {
            return context.getString(R.string.type_crash);
        }
        if (GuardType.STARTUP.equals(type)) {
            return context.getString(R.string.type_startup);
        }
        if (GuardType.THREAD.equals(type)) {
            return context.getString(R.string.type_thread);
        }
        if (GuardType.NATIVE.equals(type)) {
            return context.getString(R.string.type_native);
        }
        if (GuardType.EXIT.equals(type)) {
            return context.getString(R.string.type_exit);
        }
        if (GuardType.UI_EXIT.equals(type)) {
            return context.getString(R.string.type_ui_exit);
        }
        if (GuardType.LOOPER_QUIT.equals(type)) {
            return context.getString(R.string.type_looper);
        }
        return context.getString(R.string.type_other);
    }

    public static int typeBackground(String type) {
        if (GuardType.CRASH.equals(type)) {
            return R.drawable.bg_badge_crash;
        }
        if (GuardType.STARTUP.equals(type)) {
            return R.drawable.bg_badge_startup;
        }
        if (GuardType.THREAD.equals(type)) {
            return R.drawable.bg_badge_thread;
        }
        if (GuardType.NATIVE.equals(type)) {
            return R.drawable.bg_badge_native;
        }
        if (GuardType.isExit(type)) {
            return R.drawable.bg_badge_exit;
        }
        return R.drawable.bg_badge_other;
    }

    public static int typeTextColor(String type) {
        if (GuardType.CRASH.equals(type)) {
            return R.color.badge_crash_text;
        }
        if (GuardType.STARTUP.equals(type)) {
            return R.color.badge_startup_text;
        }
        if (GuardType.THREAD.equals(type)) {
            return R.color.badge_thread_text;
        }
        if (GuardType.NATIVE.equals(type)) {
            return R.color.badge_native_text;
        }
        if (GuardType.isExit(type)) {
            return R.color.badge_exit_text;
        }
        return R.color.on_surface_variant;
    }

    public static String shortText(String text, int max) {
        if (text == null) {
            return "";
        }
        String value = text.replace('\n', ' ').replace('\r', ' ').trim();
        if (value.length() > max) {
            value = value.substring(0, max) + "…";
        }
        return value;
    }

    public static GradientDrawable rounded(Context context, int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    public static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static Bitmap drawableToBitmap(Drawable drawable) {
        if (drawable == null) {
            return null;
        }
        try {
            int width = drawable.getIntrinsicWidth();
            int height = drawable.getIntrinsicHeight();
            if (width <= 0 || height <= 0) {
                width = 128;
                height = 128;
            }
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
            return bitmap;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void copy(Context context, String label, String text) {
        try {
            ClipboardManager manager =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null) {
                manager.setPrimaryClip(ClipData.newPlainText(label, text == null ? "" : text));
                Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable t) {
            Toast.makeText(context, R.string.copy_failed, Toast.LENGTH_SHORT).show();
        }
    }

    public static void toast(Context context, int resId) {
        Toast.makeText(context, resId, Toast.LENGTH_SHORT).show();
    }
}
