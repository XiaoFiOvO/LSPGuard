package io.github.xiaofiovo.lspguard.core;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import de.robv.android.xposed.XposedBridge;

public final class LooperGuard implements Runnable {

    private static final String TEST_NATIVE = "io.github.xiaofiovo.lspguard.action.TEST_NATIVE";
    private static final String TEST_NATIVE_THREAD = "io.github.xiaofiovo.lspguard.action.TEST_NATIVE_THREAD";
    private static final String TEST_TOKEN = "lspguard-test-2026";

    private int attempts;

    @Override
    public void run() {
        XposedBridge.log("LSPGuard: looper guard run");
        Context context = Reporter.safeContext();
        if (context == null && attempts < 40) {
            attempts++;
            Looper mainLooper = Looper.getMainLooper();
            if (mainLooper != null) {
                new Handler(mainLooper).postDelayed(this, 50L);
            }
            return;
        }

        if (context != null) {
            Reporter.setAppContext(context);
            Config config = Reporter.loadConfig(context, CrashGuard.getPackage());
            CrashGuard.applyConfig(config);
            Reporter.reportScope(context, CrashGuard.getPackage());
        }

        if (!CrashGuard.isEnabled()) {
            return;
        }

        if (context != null && CrashGuard.isNativeRecovery()) {
            NativeGuard.ensureLoaded(context);
            if (NativeGuard.isLoaded()) {
                NativeGuard.install();
                NativeGuard.setRecoveryEnabled(true);
                registerTestReceiver(context);
            }
        }

        while (true) {
            try {
                int result;
                if (NativeGuard.isLoaded()) {
                    result = NativeGuard.runProtected(new Runnable() {
                        @Override
                        public void run() {
                            Looper.loop();
                        }
                    });
                } else {
                    Looper.loop();
                    result = 0;
                }
                if (result != 0) {
                    int signal = NativeGuard.lastSignal();
                    XposedBridge.log("LSPGuard: native recovered signal=" + signal);
                    try {
                        Reporter.report(context, CrashGuard.getPackage(), CrashGuard.getProcess(),
                            Thread.currentThread().getName(), "NATIVE",
                            "Native crash (main): signal " + signal, null);
                    } catch (Throwable ignored) {
                    }
                    try {
                        Thread.sleep(50L);
                    } catch (InterruptedException ignored) {
                    }
                    continue;
                }
                return;
            } catch (Throwable throwable) {
                if (!CrashGuard.isInterceptAll() && !(throwable instanceof Exception)) {
                    CrashGuard.restoreAppHandler();
                    LooperGuard.<RuntimeException>sneakyThrow(throwable);
                }
                Context now = Reporter.safeContext();
                try {
                    Reporter.report(now, CrashGuard.getPackage(), CrashGuard.getProcess(),
                        Thread.currentThread().getName(), "CRASH",
                        Reporter.describe(throwable), throwable);
                } catch (Throwable ignored) {
                }
                try {
                    Thread.sleep(50L);
                } catch (InterruptedException ignored) {
                    // Clear the interrupt flag so a crash storm cannot spin the CPU.
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void sneakyThrow(Throwable throwable) throws T {
        throw (T) throwable;
    }

    private static void registerTestReceiver(Context context) {
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(TEST_NATIVE);
            filter.addAction(TEST_NATIVE_THREAD);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context receiverContext, Intent intent) {
                    if (intent == null || !TEST_TOKEN.equals(intent.getStringExtra("token"))) {
                        return;
                    }
                    XposedBridge.log("LSPGuard: native test broadcast " + intent.getAction());
                    if (TEST_NATIVE_THREAD.equals(intent.getAction())) {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                NativeGuard.crashForTest();
                            }
                        }, "lspguard-native-test").start();
                    } else {
                        new Handler(Looper.getMainLooper()).post(new Runnable() {
                            @Override
                            public void run() {
                                XposedBridge.log("LSPGuard: native crash runnable");
                                NativeGuard.crashForTest();
                                XposedBridge.log("LSPGuard: native crash runnable returned");
                            }
                        });
                    }
                }
            };
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(receiver, filter);
            }
            XposedBridge.log("LSPGuard: native test receiver registered");
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: native test receiver registration failed");
            XposedBridge.log(t);
        }
    }
}
