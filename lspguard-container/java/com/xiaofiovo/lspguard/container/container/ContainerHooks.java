package com.xiaofiovo.lspguard.container.container;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reflection hooks around ActivityThread:
 *
 * - replaces mInstrumentation with ContainerInstrumentation (intent rewrite + lifecycle guard)
 * - installs a Handler.Callback on ActivityThread.mH so EXECUTE_TRANSACTION /
 *   LAUNCH_ACTIVITY messages are rewritten from StubActivity to the real target activity
 *
 * The host targets API 27 so hidden-API reflection is not blocked on Android 9+.
 */
public final class ContainerHooks {

    private static final String TAG = "LspContainer";
    private static final int MSG_LAUNCH_ACTIVITY = 100;
    private static final int MSG_NEW_INTENT = 112;
    private static final int MSG_CREATE_SERVICE = 114;
    private static final int MSG_SERVICE_ARGS = 115;
    private static final int MSG_STOP_SERVICE = 116;
    private static final int MSG_BIND_SERVICE = 121;
    private static final int MSG_RELAUNCH_ACTIVITY = 126;
    private static final int MSG_EXECUTE_TRANSACTION = 159;

    private static Context sContext;
    private static Object sUnsafe;
    private static Method sObjectFieldOffset;
    private static Method sPutObject;

    private ContainerHooks() {
    }

    public static void install(Context context) {
        sContext = context.getApplicationContext();
        HiddenApiBypass.bypass();
        try {
            installInstrumentation();
        } catch (Throwable t) {
            Log.e(TAG, "install instrumentation failed", t);
        }
        try {
            installHandlerCallback();
        } catch (Throwable t) {
            Log.e(TAG, "install handler callback failed", t);
        }
        try {
            PackageManagerHook.install(sContext);
        } catch (Throwable t) {
            Log.e(TAG, "install package manager hook failed", t);
        }
        try {
            SystemServiceHooks.install(sContext);
        } catch (Throwable t) {
            Log.e(TAG, "install system service hooks failed", t);
        }
    }

    private static Object currentActivityThread() throws Exception {
        Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
        Method current = activityThreadClass.getDeclaredMethod("currentActivityThread");
        current.setAccessible(true);
        return current.invoke(null);
    }

    private static void installInstrumentation() throws Exception {
        Object thread = currentActivityThread();
        if (thread == null) {
            throw new IllegalStateException("ActivityThread is null");
        }
        Class<?> activityThreadClass = thread.getClass();
        Field field = activityThreadClass.getDeclaredField("mInstrumentation");
        field.setAccessible(true);
        Object current = field.get(thread);
        if (current instanceof ContainerInstrumentation) {
            return;
        }
        if (!(current instanceof Instrumentation)) {
            throw new IllegalStateException("unexpected instrumentation: " + current);
        }
        ContainerInstrumentation wrapper =
            new ContainerInstrumentation(sContext, (Instrumentation) current);
        if (!setField(thread, field, wrapper)) {
            throw new IllegalStateException("cannot replace mInstrumentation");
        }
        Log.i(TAG, "instrumentation installed, base=" + current);
    }

    private static void installHandlerCallback() throws Exception {
        Object thread = currentActivityThread();
        if (thread == null) {
            throw new IllegalStateException("ActivityThread is null");
        }
        Class<?> activityThreadClass = thread.getClass();
        Field mhField = activityThreadClass.getDeclaredField("mH");
        mhField.setAccessible(true);
        Object value = mhField.get(thread);
        if (!(value instanceof Handler)) {
            throw new IllegalStateException("mH is not a Handler: " + value);
        }
        Handler handler = (Handler) value;
        Field callbackField = Handler.class.getDeclaredField("mCallback");
        callbackField.setAccessible(true);
        Object old = callbackField.get(handler);
        if (old instanceof ContainerCallback) {
            return;
        }
        ContainerCallback callback = new ContainerCallback(
            old instanceof Handler.Callback ? (Handler.Callback) old : null);
        if (!setField(handler, callbackField, callback)) {
            throw new IllegalStateException("cannot replace Handler.mCallback");
        }
        Log.i(TAG, "ActivityThread.mH callback installed");
    }

    /**
     * Drops ActivityThread's LoadedApk cache for a package after re-import/delete.
     */
    public static void evictPackage(String packageName) {
        if (packageName == null) {
            return;
        }
        try {
            Object thread = currentActivityThread();
            if (thread == null) {
                return;
            }
            Class<?> activityThreadClass = thread.getClass();
            for (String name : new String[]{"mPackages", "mResourcePackages"}) {
                try {
                    Field field = activityThreadClass.getDeclaredField(name);
                    field.setAccessible(true);
                    Object value = field.get(thread);
                    if (value instanceof Map) {
                        ((Map<?, ?>) value).remove(packageName);
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "evictPackage failed", t);
        }
    }

    private static final class ContainerCallback implements Handler.Callback {
        private final Handler.Callback mBase;

        ContainerCallback(Handler.Callback base) {
            mBase = base;
        }

        @Override
        public boolean handleMessage(Message msg) {
            if (mBase != null && mBase.handleMessage(msg)) {
                return true;
            }
            try {
                if (msg.what == MSG_EXECUTE_TRANSACTION && msg.obj != null) {
                    rewriteTransaction(msg.obj);
                    rewriteLaunchingRecords();
                } else if (msg.what == MSG_LAUNCH_ACTIVITY && msg.obj != null) {
                    rewriteActivityRecord(msg.obj, false);
                } else if (msg.what == MSG_RELAUNCH_ACTIVITY && msg.obj != null) {
                    rewriteActivityRecord(msg.obj, false);
                } else if (msg.what == MSG_NEW_INTENT && msg.obj != null) {
                    rewriteActivityRecord(msg.obj, true);
                } else if (msg.what == MSG_CREATE_SERVICE && msg.obj != null) {
                    rewriteCreateService(msg.obj);
                } else if (msg.what == MSG_SERVICE_ARGS && msg.obj != null) {
                    rewriteServiceArgs(msg.obj);
                } else if (msg.what == MSG_BIND_SERVICE && msg.obj != null) {
                    rewriteServiceIntent(msg.obj, "intent");
                } else if (msg.what == MSG_STOP_SERVICE && msg.obj != null) {
                    rewriteServiceIntent(msg.obj, "intent");
                }
            } catch (Throwable t) {
                Log.e(TAG, "rewrite message failed, what=" + msg.what, t);
            }
            return false;
        }
    }

    /**
     * Android 12 creates the ActivityClientRecord in ClientTransaction.preExecute, which runs
     * before the EXECUTE_TRANSACTION message is dispatched. LaunchActivityItem.execute then
     * reads that record from mLaunchingActivities instead of its own mInfo/mIntent fields, so
     * the record has to be rewritten as well.
     */
    private static void rewriteLaunchingRecords() {
        try {
            Object thread = currentActivityThread();
            if (thread == null) {
                return;
            }
            Field field = thread.getClass().getDeclaredField("mLaunchingActivities");
            field.setAccessible(true);
            Object value = field.get(thread);
            if (!(value instanceof Map)) {
                return;
            }
            for (Object record : ((Map<?, ?>) value).values()) {
                if (record != null) {
                    rewriteActivityRecord(record, false);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "rewriteLaunchingRecords failed", t);
        }
    }

    private static void rewriteTransaction(Object transaction) {
        List<?> callbacks = null;
        try {
            Method method = transaction.getClass().getMethod("getCallbacks");
            Object value = method.invoke(transaction);
            if (value instanceof List) {
                callbacks = (List<?>) value;
            }
        } catch (Throwable ignored) {
        }
        if (callbacks == null) {
            Object value = getField(transaction, "mActivityCallbacks");
            if (value instanceof List) {
                callbacks = (List<?>) value;
            }
        }
        if (callbacks == null) {
            return;
        }
        for (Object item : callbacks) {
            if (item != null) {
                rewriteItem(item);
            }
        }
    }

    private static void rewriteItem(Object item) {
        String name = item.getClass().getName();
        if (!name.endsWith("LaunchActivityItem")
            && !name.endsWith("RelaunchActivityItem")
            && !name.endsWith("NewIntentItem")) {
            return;
        }
        ActivityInfo info = null;
        Intent intent = null;
        List<Field> fields = allFields(item.getClass());
        for (Field field : fields) {
            Object value = getField(item, field);
            if (value instanceof ActivityInfo && info == null) {
                info = (ActivityInfo) value;
            } else if (value instanceof Intent && intent == null) {
                intent = (Intent) value;
            } else if (value instanceof List && intent == null) {
                for (Object child : (List<?>) value) {
                    if (child instanceof Intent) {
                        intent = (Intent) child;
                        break;
                    }
                }
            }
        }
        if (!isStubInfo(info) && !isStubIntent(intent)) {
            return;
        }
        Intent original = originalIntent(intent);
        String packageName = targetPackage(intent, original, info);
        String className = targetClass(intent, original, info);
        if (packageName == null || className == null) {
            Log.w(TAG, "stub launch without target metadata: " + name);
            return;
        }
        ActivityInfo targetInfo = ContainerManager.get(sContext)
            .loadActivityInfo(packageName, className);
        if (targetInfo == null) {
            ContainerCrashHandler.recordStartupFailure(packageName,
                "找不到目标 Activity: " + className);
            return;
        }
        Intent launchIntent = original != null ? original : buildIntent(intent, packageName,
            className);
        for (Field field : fields) {
            Class<?> type = field.getType();
            if (ActivityInfo.class.isAssignableFrom(type)) {
                setField(item, field, targetInfo);
            } else if (Intent.class.isAssignableFrom(type)) {
                setField(item, field, launchIntent);
            } else if (List.class.isAssignableFrom(type)) {
                Object value = getField(item, field);
                if (value instanceof List) {
                    rewriteIntentList(item, field, (List<?>) value);
                }
            }
        }
        Log.i(TAG, "rewrote " + name + " -> " + packageName + "/" + className);
    }

    private static void rewriteIntentList(Object item, Field field, List<?> list) {
        boolean changed = false;
        List<Object> copy = new ArrayList<Object>();
        for (Object child : list) {
            if (child instanceof Intent && isStubIntent((Intent) child)) {
                Intent original = originalIntent((Intent) child);
                if (original != null) {
                    copy.add(original);
                    changed = true;
                    continue;
                }
            }
            copy.add(child);
        }
        if (changed) {
            try {
                @SuppressWarnings("unchecked")
                List<Object> mutable = (List<Object>) list;
                mutable.clear();
                mutable.addAll(copy);
            } catch (Throwable t) {
                setField(item, field, copy);
            }
        }
    }

    private static void rewriteActivityRecord(Object record, boolean newIntentOnly) {
        ActivityInfo info = (ActivityInfo) getField(record, "activityInfo");
        Intent intent = (Intent) getField(record, "intent");
        if (!isStubInfo(info) && !isStubIntent(intent)) {
            return;
        }
        Intent original = originalIntent(intent);
        String packageName = targetPackage(intent, original, info);
        String className = targetClass(intent, original, info);
        if (packageName == null || className == null) {
            return;
        }
        if (!newIntentOnly) {
            ActivityInfo targetInfo = ContainerManager.get(sContext)
                .loadActivityInfo(packageName, className);
            if (targetInfo == null) {
                ContainerCrashHandler.recordStartupFailure(packageName,
                    "找不到目标 Activity: " + className);
                return;
            }
            setField(record, "activityInfo", targetInfo);
            setField(record, "packageInfo", null);
        }
        setField(record, "intent", original != null ? original
            : buildIntent(intent, packageName, className));
    }

    private static void rewriteCreateService(Object data) {
        ServiceInfo info = (ServiceInfo) getField(data, "info");
        Intent intent = (Intent) getField(data, "intent");
        if (info == null || !ContainerIntents.isStubService(info.name)) {
            return;
        }
        Log.i(TAG, "createService stub=" + info.name + " intent=" + intent
            + " extras=" + (intent == null ? null : intent.getExtras()));
        Intent original = ContainerIntents.original(intent);
        String packageName = ContainerIntents.targetPackage(intent);
        String className = ContainerIntents.targetClass(intent);
        if (packageName == null || className == null) {
            String[] target = ContainerManager.get(sContext).resolveServiceStub(info.name);
            if (target != null) {
                packageName = target[0];
                className = target[1];
            }
        }
        if (packageName == null && original != null && original.getComponent() != null) {
            packageName = original.getComponent().getPackageName();
            className = original.getComponent().getClassName();
        }
        if (packageName == null || className == null) {
            Log.w(TAG, "stub service without target metadata: " + info.name);
            return;
        }
        ServiceInfo target = ContainerManager.get(sContext)
            .loadServiceInfo(packageName, className);
        if (target == null) {
            ContainerCrashHandler.recordStartupFailure(packageName,
                "找不到目标 Service: " + className);
            return;
        }
        setField(data, "info", target);
        if (original != null) {
            setField(data, "intent", original);
        }
        final Object token = getField(data, "token");
        postFixServiceContext(token);
        Log.i(TAG, "rewrote CreateServiceData -> " + packageName + "/" + className);
    }

    private static void rewriteServiceArgs(Object data) {
        Intent args = (Intent) getField(data, "args");
        Intent original = ContainerIntents.original(args);
        if (original != null) {
            setField(data, "args", original);
        }
    }

    private static void rewriteServiceIntent(Object data, String fieldName) {
        Intent intent = (Intent) getField(data, fieldName);
        Intent original = ContainerIntents.original(intent);
        if (original != null) {
            setField(data, fieldName, original);
        }
    }

    private static void postFixServiceContext(final Object token) {
        if (token == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                try {
                    Object thread = currentActivityThread();
                    if (thread == null) {
                        return;
                    }
                    Field field = thread.getClass().getDeclaredField("mServices");
                    field.setAccessible(true);
                    Object value = field.get(thread);
                    if (!(value instanceof Map)) {
                        return;
                    }
                    Object service = ((Map<?, ?>) value).get(token);
                    if (service instanceof Service) {
                        ContainerRuntime.fixOpPackage((Service) service);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "fix service context failed", t);
                }
            }
        });
    }

    private static Intent buildIntent(Intent stub, String packageName, String className) {
        Intent intent = new Intent();
        if (stub != null) {
            intent.fillIn(stub, 0);
            if (stub.getExtras() != null) {
                intent.putExtras(stub);
            }
        }
        intent.setComponent(new ComponentName(packageName, className));
        if (stub != null) {
            intent.removeExtra(StubActivity.EXTRA_ORIGINAL_INTENT);
            intent.removeExtra(StubActivity.EXTRA_TARGET_PACKAGE);
            intent.removeExtra(StubActivity.EXTRA_TARGET_CLASS);
        }
        return intent;
    }

    private static Intent originalIntent(Intent stub) {
        if (stub == null) {
            return null;
        }
        try {
            Intent original = stub.getParcelableExtra(StubActivity.EXTRA_ORIGINAL_INTENT);
            if (original != null) {
                return original;
            }
        } catch (Throwable ignored) {
        }
        String packageName = stub.getStringExtra(StubActivity.EXTRA_TARGET_PACKAGE);
        String className = stub.getStringExtra(StubActivity.EXTRA_TARGET_CLASS);
        if (packageName != null && className != null) {
            return buildIntent(stub, packageName, className);
        }
        return null;
    }

    private static String targetPackage(Intent stub, Intent original, ActivityInfo info) {
        if (original != null && original.getComponent() != null) {
            return original.getComponent().getPackageName();
        }
        if (stub != null) {
            String packageName = stub.getStringExtra(StubActivity.EXTRA_TARGET_PACKAGE);
            if (packageName != null) {
                return packageName;
            }
        }
        if (info != null && !isStubInfo(info)) {
            return info.packageName;
        }
        return null;
    }

    private static String targetClass(Intent stub, Intent original, ActivityInfo info) {
        if (original != null && original.getComponent() != null) {
            return original.getComponent().getClassName();
        }
        if (stub != null) {
            String className = stub.getStringExtra(StubActivity.EXTRA_TARGET_CLASS);
            if (className != null) {
                return className;
            }
        }
        if (info != null && !isStubInfo(info)) {
            return info.name;
        }
        return null;
    }

    private static boolean isStubInfo(ActivityInfo info) {
        return info != null && info.name != null
            && StubActivity.class.getName().equals(info.name);
    }

    private static boolean isStubIntent(Intent intent) {
        return intent != null && intent.getComponent() != null
            && StubActivity.class.getName().equals(intent.getComponent().getClassName());
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> fields = new ArrayList<Field>();
        Class<?> current = type;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                fields.add(field);
            }
            current = current.getSuperclass();
        }
        return fields;
    }

    private static Object getField(Object target, String name) {
        if (target == null) {
            return null;
        }
        Class<?> current = target.getClass();
        while (current != null && current != Object.class) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (Throwable ignored) {
            }
            current = current.getSuperclass();
        }
        return null;
    }

    private static Object getField(Object target, Field field) {
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean setField(Object target, Field field, Object value) {
        if (!Modifier.isFinal(field.getModifiers())) {
            try {
                field.setAccessible(true);
                field.set(target, value);
                return true;
            } catch (Throwable ignored) {
            }
        }
        try {
            if (sUnsafe == null) {
                Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
                Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
                theUnsafe.setAccessible(true);
                sUnsafe = theUnsafe.get(null);
                sObjectFieldOffset = unsafeClass.getMethod("objectFieldOffset", Field.class);
                sPutObject = unsafeClass.getMethod("putObject", Object.class, long.class,
                    Object.class);
            }
            long offset = ((Number) sObjectFieldOffset.invoke(sUnsafe, field)).longValue();
            sPutObject.invoke(sUnsafe, target, offset, value);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "setField failed: " + field, t);
            return false;
        }
    }

    static boolean setField(Object target, String name, Object value) {
        Class<?> current = target.getClass();
        while (current != null && current != Object.class) {
            try {
                Field field = current.getDeclaredField(name);
                return setField(target, field, value);
            } catch (Throwable ignored) {
            }
            current = current.getSuperclass();
        }
        return false;
    }
}
