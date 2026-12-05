package com.xiaofiovo.lspguard.container.container;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.Process;

import java.lang.reflect.Method;

/**
 * Loads resources out of an uninstalled APK. The public PackageManager path works on most
 * devices; AssetManager.addAssetPath is the fallback.
 */
public final class ApkResources {

    private ApkResources() {
    }

    public static Resources load(Context host, String packageName, String apkPath)
        throws Exception {
        try {
            ApplicationInfo info = new ApplicationInfo();
            info.packageName = packageName;
            info.sourceDir = apkPath;
            info.publicSourceDir = apkPath;
            info.uid = Process.myUid();
            info.flags = ApplicationInfo.FLAG_HAS_CODE;
            Resources resources = host.getPackageManager().getResourcesForApplication(info);
            if (resources != null) {
                return resources;
            }
        } catch (Throwable ignored) {
        }

        AssetManager assets = AssetManager.class.getDeclaredConstructor().newInstance();
        Method addAssetPath = AssetManager.class.getDeclaredMethod("addAssetPath", String.class);
        addAssetPath.setAccessible(true);
        Object cookie = addAssetPath.invoke(assets, apkPath);
        if (cookie instanceof Integer && ((Integer) cookie).intValue() == 0) {
            throw new IllegalStateException("addAssetPath 失败");
        }
        Resources hostResources = host.getResources();
        return new Resources(assets, hostResources.getDisplayMetrics(),
            hostResources.getConfiguration());
    }

    public static String label(Resources resources, int resId, String fallback) {
        if (resources == null || resId == 0) {
            return fallback;
        }
        try {
            return resources.getString(resId);
        } catch (Throwable t) {
            return fallback;
        }
    }

    public static Drawable drawable(Resources resources, int resId) {
        if (resources == null || resId == 0) {
            return null;
        }
        try {
            return resources.getDrawable(resId, null);
        } catch (Throwable t) {
            return null;
        }
    }
}
