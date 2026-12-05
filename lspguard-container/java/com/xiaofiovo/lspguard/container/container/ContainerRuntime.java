package com.xiaofiovo.lspguard.container.container;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.xiaofiovo.lspguard.container.ui.MainActivity;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Tracks which container activity is on top and performs crash recovery.
 */
public final class ContainerRuntime {

    public static final String EXTRA_CRASH_PACKAGE =
        "com.xiaofiovo.lspguard.container.extra.CRASH_PACKAGE";

    private static final String TAG = "LspContainer";
    private static final List<WeakReference<Activity>> sResumed =
        new ArrayList<WeakReference<Activity>>();
    private static volatile String sCurrentPackage;
    private static volatile boolean sRecovering;

    private ContainerRuntime() {
    }

    public static void setCurrentPackage(String packageName) {
        sCurrentPackage = packageName;
    }

    public static String currentPackage() {
        Activity activity = topActivity();
        if (activity != null) {
            String packageName = packageNameOf(activity);
            if (packageName != null && isContainer(activity.getApplicationContext(), packageName)) {
                return packageName;
            }
            return null;
        }
        return sCurrentPackage;
    }

    public static void onActivityResumed(Activity activity) {
        String packageName = packageNameOf(activity);
        if (packageName == null || !isContainer(activity.getApplicationContext(), packageName)) {
            return;
        }
        synchronized (sResumed) {
            removeLocked(activity);
            sResumed.add(new WeakReference<Activity>(activity));
        }
        sCurrentPackage = packageName;
    }

    public static void onActivityPaused(Activity activity) {
        synchronized (sResumed) {
            removeLocked(activity);
        }
    }

    public static void onActivityDestroyed(Activity activity) {
        synchronized (sResumed) {
            removeLocked(activity);
            if (sResumed.isEmpty()) {
                sCurrentPackage = null;
            }
        }
    }

    public static Activity topActivity() {
        synchronized (sResumed) {
            for (int i = sResumed.size() - 1; i >= 0; i--) {
                Activity activity = sResumed.get(i).get();
                if (activity == null) {
                    sResumed.remove(i);
                } else {
                    return activity;
                }
            }
        }
        return null;
    }

    public static boolean isContainerActivity(Activity activity) {
        String packageName = packageNameOf(activity);
        return packageName != null
            && isContainer(activity.getApplicationContext(), packageName);
    }

    /**
     * The framework uses Context.getOpPackageName() for app-op checks (Toast, IME,
     * startActivity, notifications). The target context reports the imported package, which
     * is not installed, so those calls are rejected. Keep getPackageName() as the target but
     * point the op package at the host.
     */
    public static void fixOpPackage(Context context) {
        if (context == null) {
            return;
        }
        try {
            String packageName = context.getPackageName();
            if (packageName == null
                || !ContainerManager.get(context).isContainerPackage(packageName)) {
                return;
            }
            Context base = context;
            while (base instanceof android.content.ContextWrapper) {
                Context next = ((android.content.ContextWrapper) base).getBaseContext();
                if (next == null || next == base) {
                    break;
                }
                base = next;
            }
            Class<?> contextImpl = Class.forName("android.app.ContextImpl");
            String hostPackage = ContainerManager.get(context).context().getPackageName();
            try {
                Field opPackage = contextImpl.getDeclaredField("mOpPackageName");
                ContainerHooks.setField(base, opPackage, hostPackage);
            } catch (Throwable ignored) {
            }
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                try {
                    Field sourceField = contextImpl.getDeclaredField("mAttributionSource");
                    sourceField.setAccessible(true);
                    Object source = sourceField.get(base);
                    if (source != null) {
                        Field stateField = source.getClass()
                            .getDeclaredField("mAttributionSourceState");
                        stateField.setAccessible(true);
                        Object state = stateField.get(source);
                        if (state != null) {
                            Class<?> stateClass = Class.forName(
                                "android.content.AttributionSourceState");
                            ContainerHooks.setField(state,
                                stateClass.getDeclaredField("packageName"), hostPackage);
                            ContainerHooks.setField(state,
                                stateClass.getDeclaredField("attributionTag"), null);
                            ContainerHooks.setField(state,
                                stateClass.getDeclaredField("uid"),
                                android.os.Process.myUid());
                            ContainerHooks.setField(state,
                                stateClass.getDeclaredField("pid"),
                                android.os.Process.myPid());
                        }
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "fix attribution source failed", t);
                }
            }
            Log.i(TAG, "opPackage " + packageName + " -> " + hostPackage
                + " base=" + base.getClass().getName()
                + " now=" + base.getOpPackageName());
        } catch (Throwable t) {
            Log.w(TAG, "fixOpPackage failed", t);
        }
    }

    private static boolean isContainer(Context context, String packageName) {
        try {
            return ContainerManager.get(context).isContainerPackage(packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    private static String packageNameOf(Activity activity) {
        if (activity == null) {
            return null;
        }
        try {
            return activity.getPackageName();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void removeLocked(Activity activity) {
        Iterator<WeakReference<Activity>> iterator = sResumed.iterator();
        while (iterator.hasNext()) {
            Activity item = iterator.next().get();
            if (item == null || item == activity) {
                iterator.remove();
            }
        }
    }

    /**
     * Finishes every container activity and brings the container home to the front.
     * Must run on the main thread.
     */
    public static void recoverFromCrash(Context context, String packageName) {
        if (context == null) {
            return;
        }
        if (sRecovering) {
            return;
        }
        sRecovering = true;
        try {
            finishContainerActivities(context);
            Intent intent = new Intent(context, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if (packageName != null) {
                intent.putExtra(EXTRA_CRASH_PACKAGE, packageName);
            }
            context.startActivity(intent);
        } catch (Throwable t) {
            Log.e(TAG, "recover failed", t);
        } finally {
            sCurrentPackage = null;
            sRecovering = false;
        }
    }

    public static void postRecovery(final Context context, final String packageName) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                recoverFromCrash(context, packageName);
            }
        });
    }

    private static void finishContainerActivities(Context context) {
        List<Activity> activities = new ArrayList<Activity>();
        synchronized (sResumed) {
            for (WeakReference<Activity> reference : sResumed) {
                Activity activity = reference.get();
                if (activity != null) {
                    activities.add(activity);
                }
            }
            sResumed.clear();
        }
        collectActivityThreadActivities(context, activities);
        for (Activity activity : activities) {
            try {
                if (!activity.isFinishing()) {
                    activity.finish();
                }
            } catch (Throwable t) {
                Log.w(TAG, "finish failed", t);
            }
        }
    }

    private static void collectActivityThreadActivities(Context context,
                                                         List<Activity> out) {
        try {
            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
            Method current = activityThreadClass.getDeclaredMethod("currentActivityThread");
            current.setAccessible(true);
            Object thread = current.invoke(null);
            if (thread == null) {
                return;
            }
            Field activitiesField = activityThreadClass.getDeclaredField("mActivities");
            activitiesField.setAccessible(true);
            Object value = activitiesField.get(thread);
            if (!(value instanceof Map)) {
                return;
            }
            for (Object record : ((Map<?, ?>) value).values()) {
                try {
                    Field activityField = record.getClass().getDeclaredField("activity");
                    activityField.setAccessible(true);
                    Object activity = activityField.get(record);
                    if (activity instanceof Activity) {
                        Activity candidate = (Activity) activity;
                        if (isContainerActivity(candidate) && !out.contains(candidate)) {
                            out.add(candidate);
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "collect activities failed", t);
        }
    }
}
