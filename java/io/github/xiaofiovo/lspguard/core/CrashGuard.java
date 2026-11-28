package io.github.xiaofiovo.lspguard.core;

import android.os.Handler;
import android.os.Looper;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.util.Collections;
import java.util.Set;

public final class CrashGuard {

    private static volatile String sPackage = "";
    private static volatile String sProcess = "";
    private static volatile ClassLoader sClassLoader;
    private static volatile Thread.UncaughtExceptionHandler sAppHandler;
    private static volatile boolean sInstalling;

    private static volatile boolean sEnabled = true;
    private static volatile boolean sInterceptExit = true;
    private static volatile boolean sInterceptAll = true;
    private static volatile boolean sInterceptUiExit = true;
    private static volatile boolean sInterceptLooperQuit = true;
    private static volatile boolean sNativeRecovery = false;

    private CrashGuard() {
    }

    public static void install(XC_LoadPackage.LoadPackageParam lpparam) {
        sPackage = lpparam.packageName;
        sProcess = lpparam.processName;
        sClassLoader = lpparam.classLoader;

        loadEarlyConfig();
        XposedBridge.log("LSPGuard: install start enabled=" + sEnabled);
        if (!sEnabled) {
            return;
        }

        sAppHandler = Thread.getDefaultUncaughtExceptionHandler();
        sInstalling = true;
        try {
            Thread.setDefaultUncaughtExceptionHandler(GuardHandler.INSTANCE);
        } finally {
            sInstalling = false;
        }
        XposedBridge.log("LSPGuard: default handler installed");

        hookSetHandler();
        hookThreadDispatch();
        if (sNativeRecovery) {
            hookThreadRun();
        }
        try {
            StartupGuard.install(lpparam.classLoader);
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: StartupGuard install failed");
            XposedBridge.log(t);
        }
        try {
            ExitGuard.install(lpparam.classLoader);
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: ExitGuard install failed");
            XposedBridge.log(t);
        }

        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper == null) {
            XposedBridge.log("LSPGuard: main looper is null for " + sPackage);
            return;
        }
        XposedBridge.log("LSPGuard: posting looper guard");
        try {
            new Handler(mainLooper).postAtFrontOfQueue(new LooperGuard());
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: LooperGuard install failed");
            XposedBridge.log(t);
        }
    }

    private static void loadEarlyConfig() {
        try {
            XSharedPreferences prefs = new XSharedPreferences("io.github.xiaofiovo.lspguard", "config");
            boolean enabled = prefs.getBoolean("enabled", true);
            boolean interceptAll = prefs.getBoolean("intercept_all", true);
            boolean interceptExit = prefs.getBoolean("intercept_exit", true);
            boolean uiExit = prefs.getBoolean("intercept_ui_exit", true);
            boolean looperQuit = prefs.getBoolean("intercept_looper_quit", true);
            boolean nativeRecovery = prefs.getBoolean("native_recovery", false);
            Set<String> disabled = prefs.getStringSet("disabled_packages",
                Collections.<String>emptySet());
            sEnabled = enabled && (disabled == null || !disabled.contains(sPackage));
            sInterceptAll = interceptAll;
            sInterceptExit = interceptExit;
            sInterceptUiExit = uiExit;
            sInterceptLooperQuit = looperQuit;
            sNativeRecovery = nativeRecovery;
        } catch (Throwable t) {
            // Keep defaults; the provider config will be applied after startup.
        }
    }

    private static void hookThreadRun() {
        try {
            XposedBridge.hookAllMethods(Thread.class, "run", new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) throws Throwable {
                    if (!NativeGuard.isLoaded()) {
                        return XposedBridge.invokeOriginalMethod(param.method, param.thisObject, param.args);
                    }
                    final MethodHookParam hookParam = param;
                    int recovered = NativeGuard.runProtected(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                XposedBridge.invokeOriginalMethod(hookParam.method,
                                    hookParam.thisObject, hookParam.args);
                            } catch (Throwable t) {
                                throw new RuntimeException(t);
                            }
                        }
                    });
                    if (recovered != 0) {
                        int signal = NativeGuard.lastSignal();
                        try {
                            Reporter.report(Reporter.safeContext(), sPackage, sProcess,
                                Thread.currentThread().getName(), "NATIVE",
                                "Native crash (thread): signal " + signal, null);
                        } catch (Throwable ignored) {
                        }
                    }
                    return null;
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook Thread.run failed");
            XposedBridge.log(t);
        }
    }

    private static void hookThreadDispatch() {
        try {
            XposedHelpers.findAndHookMethod(Thread.class, "dispatchUncaughtException",
                Throwable.class, new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) {
                        Throwable throwable = (Throwable) param.args[0];
                        GuardHandler.INSTANCE.uncaughtException(Thread.currentThread(), throwable);
                        return null;
                    }
                });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook dispatchUncaughtException failed");
            XposedBridge.log(t);
        }
        try {
            XposedHelpers.findAndHookMethod(Thread.class, "setUncaughtExceptionHandler",
                Thread.UncaughtExceptionHandler.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (sInstalling) {
                            return;
                        }
                        Thread.UncaughtExceptionHandler incoming =
                            (Thread.UncaughtExceptionHandler) param.args[0];
                        if (incoming == GuardHandler.INSTANCE) {
                            return;
                        }
                        param.args[0] = GuardHandler.INSTANCE;
                    }
                });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook setUncaughtExceptionHandler failed");
            XposedBridge.log(t);
        }
    }

    private static void hookSetHandler() {
        try {
            XposedHelpers.findAndHookMethod(Thread.class, "setDefaultUncaughtExceptionHandler",
                Thread.UncaughtExceptionHandler.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (sInstalling) {
                            return;
                        }
                        Thread.UncaughtExceptionHandler incoming =
                            (Thread.UncaughtExceptionHandler) param.args[0];
                        if (incoming == GuardHandler.INSTANCE) {
                            return;
                        }
                        sAppHandler = incoming;
                        param.args[0] = GuardHandler.INSTANCE;
                    }
                });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook setDefaultUncaughtExceptionHandler failed");
            XposedBridge.log(t);
        }
    }

    static void applyConfig(Config config) {
        sEnabled = config.enabled && !config.disabledForApp;
        sInterceptExit = config.interceptExit;
        sInterceptAll = config.interceptAll;
        sInterceptUiExit = config.interceptUiExit;
        sInterceptLooperQuit = config.interceptLooperQuit;
        sNativeRecovery = config.nativeRecovery;
    }

    static void restoreAppHandler() {
        sInstalling = true;
        try {
            Thread.setDefaultUncaughtExceptionHandler(sAppHandler);
        } finally {
            sInstalling = false;
        }
    }

    public static Thread.UncaughtExceptionHandler getAppHandler() {
        return sAppHandler;
    }

    public static boolean isEnabled() {
        return sEnabled;
    }

    public static boolean isInterceptExit() {
        return sInterceptExit;
    }

    public static boolean isInterceptAll() {
        return sInterceptAll;
    }

    public static boolean isInterceptUiExit() {
        return sInterceptUiExit;
    }

    public static boolean isInterceptLooperQuit() {
        return sInterceptLooperQuit;
    }

    public static boolean isNativeRecovery() {
        return sNativeRecovery;
    }

    public static String getPackage() {
        return sPackage;
    }

    public static String getProcess() {
        return sProcess;
    }

    public static ClassLoader getClassLoader() {
        return sClassLoader;
    }
}
