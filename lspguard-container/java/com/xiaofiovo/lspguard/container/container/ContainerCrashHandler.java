package com.xiaofiovo.lspguard.container.container;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.Looper;
import android.util.Log;

import com.xiaofiovo.lspguard.container.core.CrashRecord;
import com.xiaofiovo.lspguard.container.core.GuardType;
import com.xiaofiovo.lspguard.container.data.GuardNotifier;
import com.xiaofiovo.lspguard.container.data.GuardStore;

/**
 * Keeps the host process alive when a container app throws. On the main thread the original
 * Looper.loop() frame is already gone, so the handler records the crash, returns to the
 * container home, and enters a fresh Looper.loop() on the same thread (the nested-loop trick).
 * Background threads are allowed to die; the process survives.
 */
public final class ContainerCrashHandler implements Thread.UncaughtExceptionHandler {

    private static final String TAG = "LspContainer";

    private static ContainerCrashHandler sInstance;
    private static Context sContext;
    private static Thread.UncaughtExceptionHandler sPrevious;

    private ContainerCrashHandler() {
    }

    public static synchronized void install(Context context) {
        if (sInstance != null) {
            return;
        }
        sContext = context.getApplicationContext();
        sPrevious = Thread.getDefaultUncaughtExceptionHandler();
        sInstance = new ContainerCrashHandler();
        Thread.setDefaultUncaughtExceptionHandler(sInstance);
        Log.i(TAG, "crash handler installed, previous=" + sPrevious);
    }

    public static Context context() {
        return sContext;
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        String packageName = ContainerRuntime.currentPackage();
        boolean containerActive = packageName != null
            && ContainerManager.get(sContext).isContainerPackage(packageName);
        if (!containerActive) {
            if (sPrevious != null) {
                sPrevious.uncaughtException(thread, throwable);
            }
            return;
        }

        boolean mainThread = Looper.getMainLooper().getThread() == thread;
        record(packageName, mainThread ? GuardType.CRASH : GuardType.THREAD,
            thread.getName(), throwable, null);

        if (!mainThread) {
            // A target background thread died; the process and the UI stay alive.
            return;
        }

        Log.w(TAG, "main thread crash contained for " + packageName);
        try {
            ContainerRuntime.recoverFromCrash(sContext, packageName);
        } catch (Throwable t) {
            Log.e(TAG, "recovery failed", t);
        }
        keepMainThreadAlive(packageName);
    }

    private void keepMainThreadAlive(String packageName) {
        while (true) {
            try {
                Looper.loop();
            } catch (Throwable t) {
                record(packageName, GuardType.CRASH, Thread.currentThread().getName(), t,
                    "nested looper");
            }
            try {
                Thread.sleep(1000L);
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Called by ContainerInstrumentation around target lifecycle callbacks.
     *
     * @return true when the exception was swallowed for a container activity.
     */
    public static boolean handleLifecycle(Activity activity, Throwable throwable, String phase) {
        if (activity == null) {
            return false;
        }
        String packageName;
        try {
            packageName = activity.getPackageName();
        } catch (Throwable t) {
            return false;
        }
        if (packageName == null
            || !ContainerManager.get(activity.getApplicationContext())
                .isContainerPackage(packageName)) {
            return false;
        }
        record(packageName, GuardType.CRASH, Thread.currentThread().getName(), throwable, phase);
        if (!"onDestroy".equals(phase)) {
            ContainerRuntime.postRecovery(activity.getApplicationContext(), packageName);
        }
        return true;
    }

    public static long record(String packageName, String type, String threadName,
                              Throwable throwable, String phase) {
        try {
            Context context = sContext;
            if (context == null) {
                return 0;
            }
            String message = throwable == null ? "unknown" : throwable.toString();
            if (phase != null) {
                message = phase + ": " + message;
            }
            String stack = throwable == null ? message : Log.getStackTraceString(throwable);
            if (stack.length() > 60000) {
                stack = stack.substring(0, 60000);
            }
            String processName = processName(context);
            GuardStore store = GuardStore.get(context);
            CrashRecord record = new CrashRecord(packageName, processName, threadName,
                type, message, stack, System.currentTimeMillis());
            long id = store.addRecord(record);
            store.touchScope(packageName);
            try {
                GuardNotifier.notify(context, record, id);
            } catch (Throwable ignored) {
            }
            return id;
        } catch (Throwable t) {
            Log.e(TAG, "record crash failed", t);
            return 0;
        }
    }

    public static void recordStartupFailure(String packageName, String message) {
        try {
            Context context = sContext;
            if (context == null) {
                return;
            }
            GuardStore store = GuardStore.get(context);
            CrashRecord record = new CrashRecord(packageName, processName(context),
                Thread.currentThread().getName(), GuardType.STARTUP, message, message,
                System.currentTimeMillis());
            long id = store.addRecord(record);
            store.touchScope(packageName);
            try {
                GuardNotifier.notify(context, record, id);
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }

    private static String processName(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                String name = android.app.Application.getProcessName();
                if (name != null) {
                    return name;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            return context.getPackageName();
        } catch (Throwable t) {
            return "";
        }
    }
}
