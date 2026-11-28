package io.github.xiaofiovo.lspguard.core;

import android.app.Application;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;

import de.robv.android.xposed.AndroidAppHelper;
import de.robv.android.xposed.XposedBridge;

import java.io.PrintWriter;
import java.io.StringWriter;

public final class Reporter {

    public static final String AUTHORITY = "io.github.xiaofiovo.lspguard.provider";
    public static final Uri URI = Uri.parse("content://" + AUTHORITY);

    private static final ThreadLocal<Boolean> REPORTING = new ThreadLocal<Boolean>();
    private static volatile Context sAppContext;

    private Reporter() {
    }

    public static void setAppContext(Context context) {
        if (context == null) {
            return;
        }
        try {
            Context application = context.getApplicationContext();
            sAppContext = application != null ? application : context;
        } catch (Throwable ignored) {
            sAppContext = context;
        }
    }

    public static Context safeContext() {
        Context context = sAppContext;
        if (context != null) {
            return context;
        }
        try {
            Application application = AndroidAppHelper.currentApplication();
            if (application != null) {
                sAppContext = application;
                return application;
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> activityThread = Class.forName("android.app.ActivityThread");
            Object application = activityThread.getMethod("currentApplication").invoke(null);
            if (application instanceof Context) {
                Context ctx = (Context) application;
                sAppContext = ctx;
                return ctx;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static Config loadConfig(Context context, String packageName) {
        Config config = new Config();
        if (context == null) {
            return config;
        }
        try {
            Bundle result = context.getContentResolver().call(URI, "config", packageName, null);
            if (result != null) {
                config.enabled = result.getBoolean("enabled", true);
                config.interceptExit = result.getBoolean("intercept_exit", true);
                config.interceptAll = result.getBoolean("intercept_all", true);
                config.interceptUiExit = result.getBoolean("intercept_ui_exit", true);
                config.interceptLooperQuit = result.getBoolean("intercept_looper_quit", true);
                config.nativeRecovery = result.getBoolean("native_recovery", false);
                config.disabledForApp = result.getBoolean("disabled_for_app", false);
            }
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: config unavailable, using defaults");
        }
        return config;
    }

    public static void report(Context context, String packageName, String processName,
                              String threadName, String type, String message, Throwable throwable) {
        if (context == null) {
            context = safeContext();
        }
        if (context == null) {
            XposedBridge.log("LSPGuard: " + type + " " + message);
            if (throwable != null) {
                XposedBridge.log(throwable);
            }
            return;
        }
        final Context ctx = context;
        final String pkg = packageName;
        final String process = processName;
        final String thread = threadName;
        final String recordType = type;
        final String recordMessage = message;
        final Throwable error = throwable;
        try {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    if (Boolean.TRUE.equals(REPORTING.get())) {
                        return;
                    }
                    REPORTING.set(Boolean.TRUE);
                    try {
                        Bundle extras = new Bundle();
                        extras.putString("package", pkg);
                        extras.putString("process", process);
                        extras.putString("thread", thread);
                        extras.putString("type", recordType);
                        extras.putString("message", recordMessage == null ? "" : recordMessage);
                        extras.putString("stack", stackOf(error));
                        extras.putLong("time", System.currentTimeMillis());
                        ctx.getContentResolver().call(URI, "report", null, extras);
                    } catch (Throwable t) {
                        XposedBridge.log("LSPGuard: report failed");
                        XposedBridge.log(t);
                    } finally {
                        REPORTING.set(Boolean.FALSE);
                    }
                }
            }, "lspguard-report").start();
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: report thread failed");
            XposedBridge.log(t);
        }
    }

    public static void reportScope(Context context, String packageName) {
        if (context == null) {
            return;
        }
        final Context ctx = context;
        final String pkg = packageName;
        try {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        ctx.getContentResolver().call(URI, "scope", pkg, null);
                    } catch (Throwable ignored) {
                    }
                }
            }, "lspguard-scope").start();
        } catch (Throwable ignored) {
        }
    }

    public static String stackOf(Throwable throwable) {
        if (throwable == null) {
            return "";
        }
        try {
            StringWriter writer = new StringWriter();
            PrintWriter printer = new PrintWriter(writer);
            throwable.printStackTrace(printer);
            printer.flush();
            String text = writer.toString();
            if (text.length() > 16000) {
                text = text.substring(0, 16000) + "\n... (truncated)";
            }
            return text;
        } catch (Throwable t) {
            return String.valueOf(throwable);
        }
    }

    public static String describe(Throwable throwable) {
        if (throwable == null) {
            return "unknown";
        }
        String message = throwable.getMessage();
        return throwable.getClass().getName() + (message == null ? "" : ": " + message);
    }
}
