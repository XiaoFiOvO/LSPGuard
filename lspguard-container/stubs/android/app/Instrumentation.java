package android.app;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.UserHandle;

/**
 * Compile-time stub for hidden Instrumentation members. The real android.app.Instrumentation
 * from the boot classpath is used at runtime; only the hidden execStartActivity signatures are
 * declared here so ContainerInstrumentation can override and delegate them.
 *
 * This file is compiled into build/stubclasses and is NOT packaged into the APK.
 */
public class Instrumentation {

    public Instrumentation() {
    }

    public Application newApplication(ClassLoader cl, String className, Context context)
        throws ClassNotFoundException, IllegalAccessException, InstantiationException {
        return null;
    }

    public void callApplicationOnCreate(Application app) {
    }

    public Activity newActivity(ClassLoader cl, String className, Intent intent)
        throws ClassNotFoundException, IllegalAccessException, InstantiationException {
        return null;
    }

    public void callActivityOnCreate(Activity activity, Bundle state) {
    }

    public void callActivityOnCreate(Activity activity, Bundle state, PersistableBundle persistent) {
    }

    public void callActivityOnDestroy(Activity activity) {
    }

    public void callActivityOnRestoreInstanceState(Activity activity, Bundle state) {
    }

    public void callActivityOnRestoreInstanceState(Activity activity, Bundle state,
                                                   PersistableBundle persistent) {
    }

    public void callActivityOnPostCreate(Activity activity, Bundle state) {
    }

    public void callActivityOnPostCreate(Activity activity, Bundle state,
                                         PersistableBundle persistent) {
    }

    public void callActivityOnNewIntent(Activity activity, Intent intent) {
    }

    public void callActivityOnStart(Activity activity) {
    }

    public void callActivityOnRestart(Activity activity) {
    }

    public void callActivityOnResume(Activity activity) {
    }

    public void callActivityOnStop(Activity activity) {
    }

    public void callActivityOnSaveInstanceState(Activity activity, Bundle state) {
    }

    public void callActivityOnSaveInstanceState(Activity activity, Bundle state,
                                                PersistableBundle persistent) {
    }

    public void callActivityOnPause(Activity activity) {
    }

    public void callActivityOnUserLeaving(Activity activity) {
    }

    public void callActivityOnPictureInPictureRequested(Activity activity) {
    }

    public ActivityResult execStartActivity(Context who, IBinder contextThread, IBinder token,
                                            Activity target, Intent intent, int requestCode,
                                            Bundle options) {
        return null;
    }

    public ActivityResult execStartActivity(Context who, IBinder contextThread, IBinder token,
                                            Activity target, Intent intent, int requestCode,
                                            Bundle options, UserHandle user) {
        return null;
    }

    public void execStartActivities(Context who, IBinder contextThread, IBinder token,
                                    Activity target, Intent[] intents, Bundle options) {
    }

    public void execStartActivitiesAsUser(Context who, IBinder contextThread, IBinder token,
                                          Activity target, Intent[] intents, Bundle options,
                                          int userId) {
    }

    public ActivityResult execStartActivityAsCaller(Context who, IBinder contextThread,
                                                    IBinder token, Activity target, Intent intent,
                                                    int requestCode, Bundle options,
                                                    boolean ignoreTargetSecurity, int userId) {
        return null;
    }

    public static class ActivityResult {
        public ActivityResult(int resultCode, Intent data) {
        }

        public int getResultCode() {
            return 0;
        }

        public Intent getResultData() {
            return null;
        }
    }
}
