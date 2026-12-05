package com.xiaofiovo.lspguard.container.container;

import java.util.ArrayList;
import java.util.List;

/**
 * The subset of AndroidManifest.xml the container needs.
 */
public final class ApkManifest {
    public String packageName;
    public long versionCode;
    public String versionName;
    public String splitName;
    public int minSdk = 24;
    public int targetSdk = 33;

    public String applicationName;
    public String applicationLabel;
    public int applicationLabelRes;
    public int applicationIconRes;
    public int applicationTheme;
    public String processName;
    public boolean debuggable;

    public final List<ActivityDef> activities = new ArrayList<ActivityDef>();
    public final List<String> permissions = new ArrayList<String>();
    public String launcherActivity;

    public static final class ActivityDef {
        public String name;
        public String targetActivity;
        public boolean exported;
        public boolean enabled = true;
        public int theme;
        public int launchMode;
        public int configChanges;
        public int screenOrientation;
        public String processName;
        public boolean hasMainAction;
        public boolean hasLauncherCategory;

        public boolean isLauncher() {
            return hasMainAction && hasLauncherCategory;
        }
    }
}
