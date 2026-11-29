package com.xiaofiovo.lspguard.core;

import android.content.Context;

public final class GuardHandler implements Thread.UncaughtExceptionHandler {

    public static final GuardHandler INSTANCE = new GuardHandler();

    static {
        de.robv.android.xposed.XposedBridge.log("LSPGuard: GuardHandler class init");
    }

    private GuardHandler() {
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        if (!CrashGuard.isEnabled()) {
            Thread.UncaughtExceptionHandler appHandler = CrashGuard.getAppHandler();
            if (appHandler != null && appHandler != this) {
                appHandler.uncaughtException(thread, throwable);
            } else {
                android.os.Process.killProcess(android.os.Process.myPid());
            }
            return;
        }

        Context context = Reporter.safeContext();
        try {
            Reporter.report(context, CrashGuard.getPackage(), CrashGuard.getProcess(),
                thread == null ? "unknown" : thread.getName(), GuardType.THREAD,
                Reporter.describe(throwable), throwable);
        } catch (Throwable ignored) {
        }
        // Deliberately do not kill the process.
    }
}
