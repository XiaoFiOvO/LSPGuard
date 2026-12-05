package com.xiaofiovo.lspguard.container.container;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.UserHandle;
import android.util.Log;

/**
 * Delegating Instrumentation wrapper.
 *
 * 1. Rewrites explicit intents that point at an imported package to StubActivity, so the
 *    system server only ever sees a component declared by the host manifest.
 * 2. Catches lifecycle exceptions from container activities and reports them instead of
 *    letting ActivityThread die.
 */
public final class ContainerInstrumentation extends Instrumentation {

    private static final String TAG = "LspContainer";

    private final Instrumentation mBase;
    private final Context mContext;

    public ContainerInstrumentation(Context context, Instrumentation base) {
        mContext = context.getApplicationContext();
        mBase = base;
    }

    public Instrumentation base() {
        return mBase;
    }

    @Override
    public Application newApplication(ClassLoader cl, String className, Context context)
        throws ClassNotFoundException, IllegalAccessException, InstantiationException {
        try {
            return mBase.newApplication(cl, className, context);
        } catch (Throwable t) {
            Log.e(TAG, "newApplication failed: " + className, t);
            if (t instanceof ClassNotFoundException) {
                throw (ClassNotFoundException) t;
            }
            if (t instanceof IllegalAccessException) {
                throw (IllegalAccessException) t;
            }
            if (t instanceof InstantiationException) {
                throw (InstantiationException) t;
            }
            throw new RuntimeException(t);
        }
    }

    @Override
    public void callApplicationOnCreate(Application app) {
        if (app != null) {
            ContainerRuntime.fixOpPackage(app.getBaseContext());
        }
        try {
            mBase.callApplicationOnCreate(app);
        } catch (Throwable t) {
            String packageName = app == null ? null : app.getPackageName();
            if (packageName != null && isContainer(packageName)) {
                ContainerCrashHandler.record(packageName, "CRASH",
                    Thread.currentThread().getName(), t, "Application.onCreate");
                Log.e(TAG, "Application.onCreate contained for " + packageName, t);
                return;
            }
            rethrow(t);
        }
    }

    @Override
    public Activity newActivity(ClassLoader cl, String className, Intent intent)
        throws ClassNotFoundException, IllegalAccessException, InstantiationException {
        if (StubActivity.class.getName().equals(className)) {
            // The transaction rewrite did not run; show a readable fallback instead of a
            // blank/failed activity.
            Log.w(TAG, "StubActivity reached newActivity; transaction hook inactive, intent="
                + intent + " comp=" + (intent == null ? null : intent.getComponent())
                + " target=" + (intent == null ? null
                : intent.getStringExtra(StubActivity.EXTRA_TARGET_PACKAGE)));
            return new StubActivity();
        }
        try {
            return mBase.newActivity(cl, className, intent);
        } catch (Throwable t) {
            String packageName = targetPackage(intent);
            if (packageName != null && isContainer(packageName)) {
                ContainerCrashHandler.recordStartupFailure(packageName,
                    "无法实例化 " + className + ": " + t);
                Log.e(TAG, "newActivity failed for " + packageName, t);
                return new StubActivity();
            }
            if (t instanceof ClassNotFoundException) {
                throw (ClassNotFoundException) t;
            }
            if (t instanceof IllegalAccessException) {
                throw (IllegalAccessException) t;
            }
            if (t instanceof InstantiationException) {
                throw (InstantiationException) t;
            }
            throw new RuntimeException(t);
        }
    }

    @Override
    public void callActivityOnCreate(Activity activity, Bundle state) {
        ContainerRuntime.fixOpPackage(activity);
        try {
            mBase.callActivityOnCreate(activity, state);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onCreate")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnCreate(Activity activity, Bundle state,
                                     PersistableBundle persistent) {
        ContainerRuntime.fixOpPackage(activity);
        try {
            mBase.callActivityOnCreate(activity, state, persistent);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onCreate")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnRestoreInstanceState(Activity activity, Bundle state) {
        try {
            mBase.callActivityOnRestoreInstanceState(activity, state);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onRestoreInstanceState")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnRestoreInstanceState(Activity activity, Bundle state,
                                                   PersistableBundle persistent) {
        try {
            mBase.callActivityOnRestoreInstanceState(activity, state, persistent);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onRestoreInstanceState")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnPostCreate(Activity activity, Bundle state) {
        try {
            mBase.callActivityOnPostCreate(activity, state);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onPostCreate")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnPostCreate(Activity activity, Bundle state,
                                         PersistableBundle persistent) {
        try {
            mBase.callActivityOnPostCreate(activity, state, persistent);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onPostCreate")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnNewIntent(Activity activity, Intent intent) {
        try {
            mBase.callActivityOnNewIntent(activity, intent);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onNewIntent")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnStart(Activity activity) {
        try {
            mBase.callActivityOnStart(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onStart")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnRestart(Activity activity) {
        try {
            mBase.callActivityOnRestart(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onRestart")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnResume(Activity activity) {
        try {
            mBase.callActivityOnResume(activity);
            ContainerRuntime.onActivityResumed(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onResume")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnPause(Activity activity) {
        try {
            mBase.callActivityOnPause(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onPause")) {
                rethrow(t);
            }
        } finally {
            ContainerRuntime.onActivityPaused(activity);
        }
    }

    @Override
    public void callActivityOnStop(Activity activity) {
        try {
            mBase.callActivityOnStop(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onStop")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnSaveInstanceState(Activity activity, Bundle state) {
        try {
            mBase.callActivityOnSaveInstanceState(activity, state);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onSaveInstanceState")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnSaveInstanceState(Activity activity, Bundle state,
                                                PersistableBundle persistent) {
        try {
            mBase.callActivityOnSaveInstanceState(activity, state, persistent);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onSaveInstanceState")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnDestroy(Activity activity) {
        try {
            mBase.callActivityOnDestroy(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onDestroy")) {
                rethrow(t);
            }
        } finally {
            ContainerRuntime.onActivityDestroyed(activity);
        }
    }

    @Override
    public void callActivityOnUserLeaving(Activity activity) {
        try {
            mBase.callActivityOnUserLeaving(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onUserLeaving")) {
                rethrow(t);
            }
        }
    }

    @Override
    public void callActivityOnPictureInPictureRequested(Activity activity) {
        try {
            mBase.callActivityOnPictureInPictureRequested(activity);
        } catch (Throwable t) {
            if (!ContainerCrashHandler.handleLifecycle(activity, t, "onPictureInPictureRequested")) {
                rethrow(t);
            }
        }
    }

    @Override
    public ActivityResult execStartActivity(Context who, IBinder contextThread, IBinder token,
                                            Activity target, Intent intent, int requestCode,
                                            Bundle options) {
        return mBase.execStartActivity(caller(who), contextThread, token, target,
            rewrite(intent), requestCode, options);
    }

    @Override
    public ActivityResult execStartActivity(Context who, IBinder contextThread, IBinder token,
                                            Activity target, Intent intent, int requestCode,
                                            Bundle options, UserHandle user) {
        return mBase.execStartActivity(caller(who), contextThread, token, target,
            rewrite(intent), requestCode, options, user);
    }

    @Override
    public void execStartActivities(Context who, IBinder contextThread, IBinder token,
                                    Activity target, Intent[] intents, Bundle options) {
        mBase.execStartActivities(caller(who), contextThread, token, target,
            rewrite(intents), options);
    }

    @Override
    public void execStartActivitiesAsUser(Context who, IBinder contextThread, IBinder token,
                                          Activity target, Intent[] intents, Bundle options,
                                          int userId) {
        mBase.execStartActivitiesAsUser(caller(who), contextThread, token, target,
            rewrite(intents), options, userId);
    }

    @Override
    public ActivityResult execStartActivityAsCaller(Context who, IBinder contextThread,
                                                    IBinder token, Activity target,
                                                    Intent intent, int requestCode,
                                                    Bundle options, boolean ignoreTargetSecurity,
                                                    int userId) {
        return mBase.execStartActivityAsCaller(caller(who), contextThread, token, target,
            rewrite(intent), requestCode, options, ignoreTargetSecurity, userId);
    }

    /**
     * The system rejects a startActivity whose calling package does not belong to the caller's
     * uid. The target context reports the imported package name, so hand the framework a thin
     * wrapper that reports the host package instead.
     */
    private Context caller(Context who) {
        if (who == null || mContext == null) {
            return who;
        }
        final String hostPackage = mContext.getPackageName();
        return new ContextWrapper(who) {
            @Override
            public String getOpPackageName() {
                return hostPackage;
            }

            @Override
            public String getAttributionTag() {
                return null;
            }
        };
    }

    private Intent[] rewrite(Intent[] intents) {
        if (intents == null) {
            return null;
        }
        Intent[] result = new Intent[intents.length];
        for (int i = 0; i < intents.length; i++) {
            result[i] = rewrite(intents[i]);
        }
        return result;
    }

    private Intent rewrite(Intent intent) {
        if (intent == null || mContext == null) {
            return intent;
        }
        if (intent.getSelector() != null) {
            // A selector is resolved by the system; leave it alone.
            return intent;
        }
        ComponentName component = intent.getComponent();
        String packageName = component != null
            ? component.getPackageName() : intent.getPackage();
        if (packageName == null) {
            return intent;
        }
        try {
            ContainerManager manager = ContainerManager.get(mContext);
            if (!manager.isContainerPackage(packageName)) {
                return intent;
            }
            if (component == null) {
                ContainerApp app = manager.find(packageName);
                if (app == null || app.launcherActivity == null) {
                    return intent;
                }
                component = new ComponentName(packageName, app.launcherActivity);
            }
            if (StubActivity.class.getName().equals(component.getClassName())) {
                return intent;
            }
            Intent original = new Intent(intent);
            Intent stub = new Intent(intent);
            stub.setComponent(new ComponentName(mContext.getPackageName(),
                StubActivity.class.getName()));
            stub.putExtra(StubActivity.EXTRA_ORIGINAL_INTENT, original);
            stub.putExtra(StubActivity.EXTRA_TARGET_PACKAGE, packageName);
            stub.putExtra(StubActivity.EXTRA_TARGET_CLASS, component.getClassName());
            return stub;
        } catch (Throwable t) {
            Log.e(TAG, "rewrite intent failed", t);
            return intent;
        }
    }

    private boolean isContainer(String packageName) {
        try {
            return ContainerManager.get(mContext).isContainerPackage(packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    private String targetPackage(Intent intent) {
        if (intent == null) {
            return null;
        }
        String packageName = intent.getStringExtra(StubActivity.EXTRA_TARGET_PACKAGE);
        if (packageName != null) {
            return packageName;
        }
        ComponentName component = intent.getComponent();
        return component == null ? null : component.getPackageName();
    }

    private static void rethrow(Throwable t) {
        if (t instanceof RuntimeException) {
            throw (RuntimeException) t;
        }
        if (t instanceof Error) {
            throw (Error) t;
        }
        throw new RuntimeException(t);
    }
}
