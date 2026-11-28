package io.github.xiaofiovo.lspguard.data;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

import io.github.xiaofiovo.lspguard.core.CrashRecord;

public final class GuardProvider extends ContentProvider {

    public static final String AUTHORITY = "io.github.xiaofiovo.lspguard.provider";
    public static final Uri URI = Uri.parse("content://" + AUTHORITY);

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context context = getContext();
        if (context == null) {
            return null;
        }
        GuardStore store = GuardStore.get(context);

        if ("config".equals(method)) {
            Bundle result = new Bundle();
            result.putBoolean("enabled", store.isEnabled());
            result.putBoolean("intercept_exit", store.isInterceptExit());
            result.putBoolean("intercept_all", store.isInterceptAll());
            result.putBoolean("intercept_ui_exit", store.isInterceptUiExit());
            result.putBoolean("intercept_looper_quit", store.isInterceptLooperQuit());
            result.putBoolean("native_recovery", store.isNativeRecovery());
            result.putBoolean("disabled_for_app", arg != null && store.isDisabled(arg));
            return result;
        }

        if ("report".equals(method) && extras != null) {
            String packageName = extras.getString("package", "");
            if (packageName.length() > 0) {
                CrashRecord record = new CrashRecord();
                record.packageName = packageName;
                record.processName = extras.getString("process", "");
                record.threadName = extras.getString("thread", "");
                record.type = extras.getString("type", "CRASH");
                record.message = extras.getString("message", "");
                record.stack = extras.getString("stack", "");
                record.time = extras.getLong("time", System.currentTimeMillis());
                long recordId = store.addRecord(record);
                notifyChanged(context);
                if (store.isNotifyEnabled()) {
                    GuardNotifier.notify(context, record, recordId);
                }
            }
            return ok();
        }

        if ("scope".equals(method)) {
            store.touchScope(arg);
            notifyChanged(context);
            return ok();
        }

        if ("clear".equals(method)) {
            store.clearRecords();
            notifyChanged(context);
            return ok();
        }

        if ("set_config".equals(method) && extras != null) {
            if (extras.containsKey("enabled")) {
                store.setEnabled(extras.getBoolean("enabled"));
            }
            if (extras.containsKey("intercept_exit")) {
                store.setInterceptExit(extras.getBoolean("intercept_exit"));
            }
            if (extras.containsKey("intercept_all")) {
                store.setInterceptAll(extras.getBoolean("intercept_all"));
            }
            if (extras.containsKey("intercept_ui_exit")) {
                store.setInterceptUiExit(extras.getBoolean("intercept_ui_exit"));
            }
            if (extras.containsKey("intercept_looper_quit")) {
                store.setInterceptLooperQuit(extras.getBoolean("intercept_looper_quit"));
            }
            notifyChanged(context);
            return ok();
        }

        return null;
    }

    private static Bundle ok() {
        Bundle bundle = new Bundle();
        bundle.putBoolean("ok", true);
        return bundle;
    }

    private static void notifyChanged(Context context) {
        try {
            context.getContentResolver().notifyChange(URI, null);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
