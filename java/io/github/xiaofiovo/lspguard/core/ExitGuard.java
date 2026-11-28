package io.github.xiaofiovo.lspguard.core;

import android.app.Activity;
import android.os.Looper;
import android.os.Process;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class ExitGuard {

    private ExitGuard() {
    }

    public static void install(ClassLoader classLoader) {
        hook(classLoader, "java.lang.System", "exit", "EXIT", new Class<?>[]{int.class});
        hook(classLoader, "java.lang.Runtime", "exit", "EXIT", new Class<?>[]{int.class});
        hook(classLoader, "java.lang.Runtime", "halt", "EXIT", new Class<?>[]{int.class});
        hook(classLoader, "android.os.Process", "killProcess", "EXIT", new Class<?>[]{int.class});
        hook(classLoader, "android.os.Process", "killProcessQuiet", "EXIT", new Class<?>[]{int.class});
        hook(classLoader, "android.os.Process", "killProcessGroup", "EXIT", new Class<?>[]{int.class, int.class});
        hook(classLoader, "android.os.Process", "sendSignal", "EXIT", new Class<?>[]{int.class, int.class});
        hook(classLoader, "android.os.Looper", "quit", "LOOPER_QUIT", new Class<?>[]{});
        hook(classLoader, "android.os.Looper", "quitSafely", "LOOPER_QUIT", new Class<?>[]{});
        hook(classLoader, "android.app.Activity", "finish", "UI_EXIT", new Class<?>[]{});
        hook(classLoader, "android.app.Activity", "finishAffinity", "UI_EXIT", new Class<?>[]{});
        hook(classLoader, "android.app.Activity", "finishAndRemoveTask", "UI_EXIT", new Class<?>[]{});
        hook(classLoader, "android.app.Activity", "moveTaskToBack", "UI_EXIT", new Class<?>[]{boolean.class});
        hook(classLoader, "android.app.Activity", "moveTaskToBack", "UI_EXIT", new Class<?>[]{boolean.class, boolean.class});
        hook(classLoader, "android.system.Os", "kill", "EXIT", new Class<?>[]{int.class, int.class});
        hook(classLoader, "android.system.Os", "exit", "EXIT", new Class<?>[]{int.class});
    }

    private static void hook(ClassLoader classLoader, String className, String methodName,
                             final String type, Class<?>[] parameterTypes) {
        try {
            Object[] arguments = new Object[parameterTypes.length + 1];
            for (int i = 0; i < parameterTypes.length; i++) {
                arguments[i] = parameterTypes[i];
            }
            arguments[parameterTypes.length] = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!CrashGuard.isEnabled()) {
                        return;
                    }
                    if (!CrashGuard.isInterceptExit() && !"UI_EXIT".equals(type)) {
                        return;
                    }
                    if (!shouldBlock(param, type)) {
                        return;
                    }
                    String label = labelOf(param);
                    try {
                        Reporter.report(Reporter.safeContext(), CrashGuard.getPackage(),
                            CrashGuard.getProcess(), Thread.currentThread().getName(),
                            type, label, new Throwable(label));
                    } catch (Throwable ignored) {
                    }
                    String method = param.method == null ? "" : param.method.getName();
                    param.setResult("moveTaskToBack".equals(method) ? Boolean.TRUE : null);
                }
            };
            XposedHelpers.findAndHookMethod(className, classLoader, methodName, arguments);
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: hook " + className + "." + methodName + " failed");
            XposedBridge.log(t);
        }
    }

    private static boolean shouldBlock(XC_MethodHook.MethodHookParam param, String type) {
        String method = param.method == null ? "" : param.method.getName();
        if ("LOOPER_QUIT".equals(type)) {
            return CrashGuard.isInterceptLooperQuit() && param.thisObject == Looper.getMainLooper();
        }
        if ("UI_EXIT".equals(type)) {
            if (!CrashGuard.isInterceptUiExit() || !(param.thisObject instanceof Activity)) {
                return false;
            }
            if ("finish".equals(method)) {
                try {
                    return ((Activity) param.thisObject).isTaskRoot();
                } catch (Throwable t) {
                    return false;
                }
            }
            return true;
        }
        if ("kill".equals(method)) {
            if (param.args == null || param.args.length < 2
                || !(param.args[0] instanceof Integer)
                || !(param.args[1] instanceof Integer)) {
                return false;
            }
            int pid = ((Integer) param.args[0]).intValue();
            int signal = ((Integer) param.args[1]).intValue();
            return pid == Process.myPid() && (signal == 9 || signal == 15);
        }
        if ("sendSignal".equals(method)) {
            if (param.args == null || param.args.length < 2
                || !(param.args[0] instanceof Integer)
                || !(param.args[1] instanceof Integer)) {
                return false;
            }
            int pid = ((Integer) param.args[0]).intValue();
            int signal = ((Integer) param.args[1]).intValue();
            return pid == Process.myPid() && (signal == 9 || signal == 15);
        }
        if ("killProcess".equals(method) || "killProcessQuiet".equals(method)) {
            if (param.args == null || param.args.length < 1
                || !(param.args[0] instanceof Integer)) {
                return false;
            }
            int pid = ((Integer) param.args[0]).intValue();
            return pid == Process.myPid();
        }
        if ("killProcessGroup".equals(method)) {
            if (param.args == null || param.args.length < 2
                || !(param.args[1] instanceof Integer)) {
                return false;
            }
            int pid = ((Integer) param.args[1]).intValue();
            return pid == Process.myPid();
        }
        return true;
    }

    private static String labelOf(XC_MethodHook.MethodHookParam param) {
        String method = param.method == null ? "unknown" : param.method.getName();
        StringBuilder builder = new StringBuilder("拦截到退出请求: ").append(method);
        if (param.args != null && param.args.length > 0) {
            builder.append('(');
            for (int i = 0; i < param.args.length; i++) {
                if (i > 0) {
                    builder.append(", ");
                }
                builder.append(param.args[i]);
            }
            builder.append(')');
        }
        return builder.toString();
    }
}
