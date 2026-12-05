package com.xiaofiovo.lspguard.container.container;

/**
 * One imported APK. Persisted in guard.db (table containers).
 */
public final class ContainerApp {
    public String packageName;
    public String label;
    public String versionName;
    public long versionCode;
    public String launcherActivity;
    public String applicationClass;
    public String apkPath;
    public String dataDir;
    public String nativeLibDir;
    public String iconPath;
    public long importedTime;
    public long lastLaunchTime;
    public int launchCount;
    public int minSdk;
    public int targetSdk;
    public int applicationTheme;
    public int activityCount;
    public int permissionCount;
    public String permissions;
    public String abi;
    public boolean hasNativeLibs;

    public String displayName() {
        if (label != null && label.length() > 0) {
            return label;
        }
        return packageName == null ? "" : packageName;
    }
}
