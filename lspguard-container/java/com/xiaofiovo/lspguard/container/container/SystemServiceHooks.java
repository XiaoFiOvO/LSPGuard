package com.xiaofiovo.lspguard.container.container;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Process;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/**
 * Replaces the in-process IActivityManager / IActivityTaskManager Binder singletons with
 * dynamic proxies. This is the layer VirtualApp/BlackBox use to make the framework treat an
 * imported package as a real installed package for services, permissions and uid queries.
 */
public final class SystemServiceHooks {

    private static final String TAG = "LspContainer";

    private SystemServiceHooks() {
    }

    public static void install(Context context) {
        try {
            installActivityManager(context.getApplicationContext());
        } catch (Throwable t) {
            Log.w(TAG, "activity manager hook failed", t);
        }
        try {
            installActivityTaskManager(context.getApplicationContext());
        } catch (Throwable t) {
            Log.w(TAG, "activity task manager hook failed", t);
        }
    }

    private static void installActivityManager(Context context) throws Exception {
        Class<?> iface = Class.forName("android.app.IActivityManager");
        Class<?> managerClass = Class.forName("android.app.ActivityManager");
        Object original = null;
        try {
            Method getService = managerClass.getDeclaredMethod("getService");
            getService.setAccessible(true);
            original = getService.invoke(null);
        } catch (Throwable ignored) {
        }
        Object singleton = getStatic(managerClass, "IActivityManagerSingleton");
        if (singleton == null || original == null) {
            return;
        }
        Field instance = Class.forName("android.util.Singleton")
            .getDeclaredField("mInstance");
        instance.setAccessible(true);
        Object current = instance.get(singleton);
        if (current instanceof Proxy && Proxy.isProxyClass(current.getClass())) {
            return;
        }
        Object proxy = Proxy.newProxyInstance(iface.getClassLoader(),
            new Class<?>[]{iface}, new ActivityManagerStub(context, original));
        if (!ContainerHooks.setField(singleton, instance, proxy)) {
            throw new IllegalStateException("cannot replace IActivityManager");
        }
        Log.i(TAG, "IActivityManager proxy installed");
    }

    private static void installActivityTaskManager(Context context) throws Exception {
        Class<?> iface;
        Class<?> managerClass;
        try {
            iface = Class.forName("android.app.IActivityTaskManager");
            managerClass = Class.forName("android.app.ActivityTaskManager");
        } catch (Throwable t) {
            return;
        }
        Object original = null;
        try {
            Method getService = managerClass.getDeclaredMethod("getService");
            getService.setAccessible(true);
            original = getService.invoke(null);
        } catch (Throwable ignored) {
        }
        Object singleton = getStatic(managerClass, "IActivityTaskManagerSingleton");
        if (singleton == null || original == null) {
            return;
        }
        Field instance = Class.forName("android.util.Singleton")
            .getDeclaredField("mInstance");
        instance.setAccessible(true);
        Object current = instance.get(singleton);
        if (current instanceof Proxy && Proxy.isProxyClass(current.getClass())) {
            return;
        }
        Object proxy = Proxy.newProxyInstance(iface.getClassLoader(),
            new Class<?>[]{iface}, new ActivityTaskManagerStub(context, original));
        if (!ContainerHooks.setField(singleton, instance, proxy)) {
            throw new IllegalStateException("cannot replace IActivityTaskManager");
        }
        Log.i(TAG, "IActivityTaskManager proxy installed");
    }

    private static Object getStatic(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void replaceArgument(Object[] args, Object from, Object to) {
        if (args == null) {
            return;
        }
        for (int i = 0; i < args.length; i++) {
            if (args[i] == from) {
                args[i] = to;
            }
        }
    }

    private static void replaceCallingPackage(Object[] args, String targetPackage,
                                              String hostPackage) {
        if (args == null || targetPackage == null || hostPackage == null) {
            return;
        }
        for (int i = 0; i < args.length; i++) {
            if (targetPackage.equals(args[i])) {
                args[i] = hostPackage;
            }
        }
    }

    private static Object rewriteServiceResult(Object result, Intent original) {
        if (!(result instanceof ComponentName) || original == null
            || original.getComponent() == null) {
            return result;
        }
        ComponentName component = (ComponentName) result;
        if (ContainerIntents.isStubService(component.getClassName())) {
            return original.getComponent();
        }
        return result;
    }

    private static final class ActivityManagerStub extends MethodInvocationStub<Object> {
        private final Context mContext;

        ActivityManagerStub(Context context, Object base) {
            super(base);
            mContext = context;
        }

        @Override
        protected void onBindMethods() {
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "startService";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return serviceCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "startServiceWithFeature";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return serviceCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "bindService";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return serviceCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "bindServiceInstance";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return serviceCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "bindIsolatedService";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return serviceCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "stopService";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return serviceCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "startActivity";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return activityCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "startActivityAsUser";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return activityCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "checkPermission";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    String packageName = containerPackage(args);
                    if (packageName != null) {
                        return PackageManager.PERMISSION_GRANTED;
                    }
                    return invokeOriginal(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "checkSelfPermission";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    String packageName = containerPackage(args);
                    if (packageName != null) {
                        return PackageManager.PERMISSION_GRANTED;
                    }
                    return invokeOriginal(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "getPackageUid";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    String packageName = containerPackage(args);
                    if (packageName != null) {
                        return Process.myUid();
                    }
                    return invokeOriginal(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "getPackagesForUid";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    if (args != null && args.length > 0 && args[0] instanceof Integer
                        && (Integer) args[0] == Process.myUid()) {
                        return containerPackages();
                    }
                    return invokeOriginal(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "publishService";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    if (args != null && args.length > 1 && args[1] instanceof Intent) {
                        Intent target = (Intent) args[1];
                        Intent stub = ContainerIntents.serviceStub(mContext, target);
                        if (stub != target) {
                            args[1] = stub;
                        }
                    }
                    Log.i(TAG, "publishService token=" + (args == null || args.length < 1
                        ? null : args[0]) + " intent=" + (args == null || args.length < 2
                        ? null : args[1]) + " binder=" + (args == null || args.length < 3
                        ? null : args[2]));
                    return invokeOriginal(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "serviceDoneExecuting";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    Log.i(TAG, "serviceDoneExecuting token=" + (args == null || args.length < 1
                        ? null : args[0]));
                    return invokeOriginal(who, method, args);
                }
            });
        }

        private Object serviceCall(Object who, Method method, Object[] args) throws Throwable {
            Intent target = null;
            if (args != null) {
                for (Object arg : args) {
                    if (arg instanceof Intent
                        && ContainerIntents.serviceStub(mContext, (Intent) arg) != arg) {
                        target = (Intent) arg;
                        break;
                    }
                }
            }
            if (target == null) {
                return invokeOriginal(who, method, args);
            }
            String targetPackage = target.getComponent().getPackageName();
            String hostPackage = mContext.getPackageName();
            Intent stub = ContainerIntents.serviceStub(mContext, target);
            replaceArgument(args, target, stub);
            replaceCallingPackage(args, targetPackage, hostPackage);
            Log.i(TAG, "serviceCall " + method.getName() + " " + target.getComponent()
                + " -> " + stub.getComponent() + " extras=" + stub.getExtras());
            Object result = invokeOriginal(who, method, args);
            Log.i(TAG, "serviceCall result=" + result);
            return rewriteServiceResult(result, target);
        }

        private Object activityCall(Object who, Method method, Object[] args) throws Throwable {
            Intent target = null;
            if (args != null) {
                for (Object arg : args) {
                    if (arg instanceof Intent
                        && ContainerIntents.activityStub(mContext, (Intent) arg) != arg) {
                        target = (Intent) arg;
                        break;
                    }
                }
            }
            if (target == null) {
                return invokeOriginal(who, method, args);
            }
            String targetPackage = target.getComponent() == null
                ? target.getPackage() : target.getComponent().getPackageName();
            Intent stub = ContainerIntents.activityStub(mContext, target);
            replaceArgument(args, target, stub);
            replaceCallingPackage(args, targetPackage, mContext.getPackageName());
            return invokeOriginal(who, method, args);
        }

        private String containerPackage(Object[] args) {
            if (args == null) {
                return null;
            }
            for (Object arg : args) {
                if (arg instanceof String) {
                    try {
                        if (ContainerManager.get(mContext)
                            .isContainerPackage((String) arg)) {
                            return (String) arg;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            return null;
        }

        private String[] containerPackages() {
            List<String> packages = new ArrayList<String>();
            for (ContainerApp app : ContainerManager.get(mContext).list()) {
                packages.add(app.packageName);
            }
            return packages.toArray(new String[0]);
        }
    }

    private static final class ActivityTaskManagerStub extends MethodInvocationStub<Object> {
        private final Context mContext;

        ActivityTaskManagerStub(Context context, Object base) {
            super(base);
            mContext = context;
        }

        @Override
        protected void onBindMethods() {
            for (String name : new String[]{
                "startActivity", "startActivityAsUser", "startActivityAndWait",
                "startActivityWithConfig", "startActivityAsCaller"
            }) {
                addMethodProxy(new ActivityProxy(name));
            }
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "startActivities";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return activitiesCall(who, method, args);
                }
            });
            addMethodProxy(new MethodProxy() {
                @Override
                public String name() {
                    return "startActivitiesAsUser";
                }

                @Override
                public Object call(Object who, Method method, Object[] args) throws Throwable {
                    return activitiesCall(who, method, args);
                }
            });
        }

        private final class ActivityProxy implements MethodProxy {
            private final String mName;

            ActivityProxy(String name) {
                mName = name;
            }

            @Override
            public String name() {
                return mName;
            }

            @Override
            public Object call(Object who, Method method, Object[] args) throws Throwable {
                Intent target = null;
                if (args != null) {
                    for (Object arg : args) {
                        if (arg instanceof Intent
                            && ContainerIntents.activityStub(mContext, (Intent) arg) != arg) {
                            target = (Intent) arg;
                            break;
                        }
                    }
                }
                if (target == null) {
                    return invokeOriginal(who, method, args);
                }
                String targetPackage = target.getComponent() == null
                    ? target.getPackage() : target.getComponent().getPackageName();
                Intent stub = ContainerIntents.activityStub(mContext, target);
                replaceArgument(args, target, stub);
                replaceCallingPackage(args, targetPackage, mContext.getPackageName());
                return invokeOriginal(who, method, args);
            }
        }

        private Object activitiesCall(Object who, Method method, Object[] args) throws Throwable {
            if (args == null) {
                return invokeOriginal(who, method, args);
            }
            for (Object arg : args) {
                if (arg instanceof Intent[]) {
                    Intent[] intents = (Intent[]) arg;
                    Intent[] stubs = new Intent[intents.length];
                    for (int i = 0; i < intents.length; i++) {
                        stubs[i] = ContainerIntents.activityStub(mContext, intents[i]);
                    }
                    replaceArgument(args, intents, stubs);
                }
            }
            return invokeOriginal(who, method, args);
        }
    }
}
