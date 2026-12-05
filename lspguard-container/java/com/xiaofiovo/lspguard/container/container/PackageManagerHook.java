package com.xiaofiovo.lspguard.container.container;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Makes PackageManager answer for imported packages. Without this, a target calling
 * getPackageManager().getPackageInfo(getPackageName(), ...) gets NameNotFoundException
 * because the package was never installed into the system package database.
 */
final class PackageManagerHook {

    private static final String TAG = "LspContainer";

    private PackageManagerHook() {
    }

    static void install(Context context) {
        try {
            context.getPackageManager();
            Class<?> activityThread = Class.forName("android.app.ActivityThread");
            Field field = activityThread.getDeclaredField("sPackageManager");
            field.setAccessible(true);
            Object original = field.get(null);
            if (original == null) {
                Method get = activityThread.getDeclaredMethod("getPackageManager");
                get.setAccessible(true);
                original = get.invoke(null);
            }
            if (original == null) {
                Log.w(TAG, "package manager hook: no service");
                return;
            }
            if (Proxy.isProxyClass(original.getClass())) {
                return;
            }
            Class<?> iface = Class.forName("android.content.pm.IPackageManager");
            Object proxy = Proxy.newProxyInstance(iface.getClassLoader(),
                new Class<?>[]{iface}, new Handler(context.getApplicationContext(), original));
            field.set(null, proxy);
            Log.i(TAG, "package manager hook installed");
        } catch (Throwable t) {
            Log.w(TAG, "package manager hook failed", t);
        }
    }

    private static final class Handler implements InvocationHandler {
        private final Context mContext;
        private final Object mOriginal;

        Handler(Context context, Object original) {
            mContext = context;
            mOriginal = original;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            try {
                String name = method.getName();
                if ("checkPermission".equals(name) || "checkSelfPermission".equals(name)) {
                    if (findContainerPackage(args) != null) {
                        return PackageManager.PERMISSION_GRANTED;
                    }
                }
                if ("checkSignatures".equals(name)) {
                    if (findContainerPackage(args) != null) {
                        return PackageManager.SIGNATURE_MATCH;
                    }
                }
                if ("checkUidSignatures".equals(name) && args != null) {
                    for (Object arg : args) {
                        if (arg instanceof Integer && (Integer) arg == Process.myUid()) {
                            return PackageManager.SIGNATURE_MATCH;
                        }
                    }
                }
                if ("getPackagesForUid".equals(name) && args != null
                    && args.length > 0 && args[0] instanceof Integer
                    && (Integer) args[0] == Process.myUid()) {
                    return containerPackages();
                }
                if (args != null && args.length >= 1 && args[0] instanceof String) {
                    String packageName = (String) args[0];
                    ContainerManager manager = ContainerManager.get(mContext);
                    ContainerApp app = manager.find(packageName);
                    if (app != null) {
                        if ("getPackageInfo".equals(name)) {
                            PackageInfo info = manager.loadPackageInfo(app);
                            info.applicationInfo = manager.buildApplicationInfo(app, info);
                            return info;
                        }
                        if ("getApplicationInfo".equals(name)) {
                            PackageInfo info = manager.loadPackageInfo(app);
                            return manager.buildApplicationInfo(app, info);
                        }
                        if ("getPackageUid".equals(name)) {
                            return Process.myUid();
                        }
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "package manager intercept failed: " + method.getName(), t);
            }
            try {
                return method.invoke(mOriginal, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        private String findContainerPackage(Object[] args) {
            if (args == null) {
                return null;
            }
            for (Object arg : args) {
                if (arg instanceof String) {
                    try {
                        if (ContainerManager.get(mContext).isContainerPackage((String) arg)) {
                            return (String) arg;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            return null;
        }

        private String[] containerPackages() {
            java.util.List<String> packages = new java.util.ArrayList<String>();
            for (ContainerApp app : ContainerManager.get(mContext).list()) {
                packages.add(app.packageName);
            }
            return packages.toArray(new String[0]);
        }
    }
}
