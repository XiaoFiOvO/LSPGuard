package com.xiaofiovo.lspguard.core;

import android.app.Application;
import android.content.Context;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

import java.lang.reflect.InvocationTargetException;

public final class StartupGuard {

    private StartupGuard() {
    }

    public static void install(ClassLoader classLoader) {
        hookAttach(classLoader);
        hookCallApplicationOnCreate(classLoader);
        hookInstallContentProviders(classLoader);
    }

    private static void hookAttach(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod("android.app.Application", classLoader,
                "attach", Context.class, new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) throws Throwable {
                        return invoke(param, "attachBaseContext");
                    }
                });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook Application.attach failed");
            XposedBridge.log(t);
        }
    }

    private static void hookCallApplicationOnCreate(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod("android.app.Instrumentation", classLoader,
                "callApplicationOnCreate", Application.class, new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) throws Throwable {
                        return invoke(param, "Application.onCreate");
                    }
                });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook callApplicationOnCreate failed");
            XposedBridge.log(t);
        }
    }

    private static void hookInstallContentProviders(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod("android.app.ActivityThread", classLoader,
                "installContentProviders", Context.class, java.util.List.class,
                new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) throws Throwable {
                        return invoke(param, "ContentProvider.onCreate");
                    }
                });
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook installContentProviders failed");
            XposedBridge.log(t);
        }
    }

    private static Object invoke(XC_MethodHook.MethodHookParam param, String stage) throws Throwable {
        try {
            Object result = XposedBridge.invokeOriginalMethod(param.method, param.thisObject, param.args);
            Context context = contextOf(param);
            if (context != null) {
                Reporter.setAppContext(context);
            }
            return result;
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            return handle(stage, cause, contextOf(param));
        } catch (Throwable t) {
            return handle(stage, t, contextOf(param));
        }
    }

    private static Context contextOf(XC_MethodHook.MethodHookParam param) {
        if (param.thisObject instanceof Context) {
            return (Context) param.thisObject;
        }
        if (param.args != null) {
            for (Object arg : param.args) {
                if (arg instanceof Context) {
                    return (Context) arg;
                }
            }
        }
        return Reporter.safeContext();
    }

    private static Object handle(String stage, Throwable cause, Context context) throws Throwable {
        if (context != null) {
            Reporter.setAppContext(context);
        }
        if (!CrashGuard.isInterceptAll()) {
            throw cause;
        }
        try {
            Reporter.report(context, CrashGuard.getPackage(),
                CrashGuard.getProcess(), Thread.currentThread().getName(), GuardType.STARTUP,
                "启动阶段(" + stage + "): " + Reporter.describe(cause), cause);
        } catch (Throwable ignored) {
        }
        return null;
    }
}
