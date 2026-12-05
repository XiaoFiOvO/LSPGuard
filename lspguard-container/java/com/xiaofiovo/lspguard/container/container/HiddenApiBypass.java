package com.xiaofiovo.lspguard.container.container;

import android.util.Log;

import java.lang.reflect.Method;

/**
 * Lifts the hidden-API reflection restriction for this process. Android 9+ blocks a handful
 * of ActivityThread fields (mLaunchingActivities is one of them) even for old targetSdk apps
 * on some builds. The call chain below makes the actual lookup run as java.lang.reflect.Method,
 * which is trusted by the runtime.
 */
final class HiddenApiBypass {

    private static final String TAG = "LspContainer";

    private HiddenApiBypass() {
    }

    static void bypass() {
        try {
            Method forName = Class.class.getDeclaredMethod("forName", String.class);
            Method getDeclaredMethod = Class.class.getDeclaredMethod("getDeclaredMethod",
                String.class, Class[].class);
            Class<?> vmRuntimeClass = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
            Method getRuntime = (Method) getDeclaredMethod.invoke(vmRuntimeClass,
                "getRuntime", null);
            Method setHiddenApiExemptions = (Method) getDeclaredMethod.invoke(vmRuntimeClass,
                "setHiddenApiExemptions", new Class[]{String[].class});
            Object vmRuntime = getRuntime.invoke(null);
            setHiddenApiExemptions.invoke(vmRuntime, new Object[]{new String[]{"L"}});
            Log.i(TAG, "hidden api exemptions installed");
        } catch (Throwable t) {
            Log.w(TAG, "hidden api bypass failed", t);
        }
    }
}
