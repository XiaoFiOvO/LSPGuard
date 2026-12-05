package com.xiaofiovo.lspguard.container.container;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads package metadata straight from an APK. PackageManager.getPackageArchiveInfo gives us
 * ActivityInfo/ApplicationInfo objects, but it does not expose intent filters, so the launcher
 * activity has to come from the binary manifest.
 */
public final class ApkManifestParser {

    private ApkManifestParser() {
    }

    public static ApkManifest parse(File apk) throws Exception {
        ZipFile zip = new ZipFile(apk);
        try {
            ZipEntry entry = zip.getEntry("AndroidManifest.xml");
            if (entry == null) {
                throw new IllegalArgumentException("APK 中没有 AndroidManifest.xml");
            }
            InputStream input = zip.getInputStream(entry);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) > 0) {
                output.write(buffer, 0, count);
            }
            input.close();
            return parseBytes(output.toByteArray());
        } finally {
            try {
                zip.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static ApkManifest parseBytes(byte[] data) throws Exception {
        BinaryXml.Element root = BinaryXml.parse(data);
        if (!"manifest".equals(root.name)) {
            throw new IllegalArgumentException("manifest 根节点异常: " + root.name);
        }
        ApkManifest info = new ApkManifest();
        info.packageName = root.attrString("package");
        if (info.packageName == null || info.packageName.length() == 0) {
            throw new IllegalArgumentException("APK 包名为空");
        }
        info.splitName = root.attrString("split");
        BinaryXml.Attr versionCode = root.attr("versionCode");
        info.versionCode = versionCode == null ? 0 : versionCode.asInt(0);
        info.versionName = root.attrString("versionName");
        if (info.versionName == null) {
            info.versionName = String.valueOf(info.versionCode);
        }

        BinaryXml.Element usesSdk = root.child("uses-sdk");
        if (usesSdk != null) {
            info.minSdk = sdkInt(usesSdk.attr("minSdkVersion"), 24);
            info.targetSdk = sdkInt(usesSdk.attr("targetSdkVersion"), 33);
        }

        for (BinaryXml.Element child : root.children("uses-permission")) {
            String name = child.attrString("name");
            if (name != null && name.length() > 0 && !info.permissions.contains(name)) {
                info.permissions.add(name);
            }
        }
        for (BinaryXml.Element child : root.children("uses-permission-sdk-23")) {
            String name = child.attrString("name");
            if (name != null && name.length() > 0 && !info.permissions.contains(name)) {
                info.permissions.add(name);
            }
        }

        BinaryXml.Element application = root.child("application");
        if (application != null) {
            info.applicationName = normalize(info.packageName, application.attrString("name"));
            info.applicationLabel = literal(application.attr("label"));
            info.applicationLabelRes = reference(application.attr("label"));
            info.applicationIconRes = reference(application.attr("icon"));
            info.applicationTheme = reference(application.attr("theme"));
            info.processName = application.attrString("process");
            info.debuggable = application.attrBoolean("debuggable", false);

            for (BinaryXml.Element child : application.children) {
                if ("activity".equals(child.name)) {
                    ApkManifest.ActivityDef activity = readActivity(info, child, false);
                    if (activity != null) {
                        info.activities.add(activity);
                    }
                } else if ("activity-alias".equals(child.name)) {
                    ApkManifest.ActivityDef activity = readActivity(info, child, true);
                    if (activity != null) {
                        info.activities.add(activity);
                    }
                }
            }
        }

        for (ApkManifest.ActivityDef activity : info.activities) {
            if (activity.isLauncher()) {
                info.launcherActivity = activity.targetActivity != null
                    ? activity.targetActivity : activity.name;
                break;
            }
        }
        if (info.launcherActivity == null && !info.activities.isEmpty()) {
            // Some launchers omit the intent filter; the first activity is the best guess.
            info.launcherActivity = info.activities.get(0).name;
        }
        return info;
    }

    private static ApkManifest.ActivityDef readActivity(ApkManifest manifest,
                                                        BinaryXml.Element element,
                                                        boolean alias) {
        ApkManifest.ActivityDef activity = new ApkManifest.ActivityDef();
        String name = normalize(manifest.packageName, element.attrString("name"));
        if (name == null) {
            return null;
        }
        activity.name = name;
        if (alias) {
            activity.targetActivity =
                normalize(manifest.packageName, element.attrString("targetActivity"));
        }
        activity.exported = element.attrBoolean("exported", true);
        activity.enabled = element.attrBoolean("enabled", true);
        activity.theme = reference(element.attr("theme"));
        activity.launchMode = element.attrInt("launchMode", 0);
        activity.configChanges = element.attrInt("configChanges", 0);
        activity.screenOrientation = element.attrInt("screenOrientation", -1);
        activity.processName = element.attrString("process");
        for (BinaryXml.Element filter : element.children("intent-filter")) {
            for (BinaryXml.Element action : filter.children("action")) {
                String actionName = action.attrString("name");
                if ("android.intent.action.MAIN".equals(actionName)) {
                    activity.hasMainAction = true;
                }
            }
            for (BinaryXml.Element category : filter.children("category")) {
                String categoryName = category.attrString("name");
                if ("android.intent.category.LAUNCHER".equals(categoryName)) {
                    activity.hasLauncherCategory = true;
                }
            }
        }
        return activity;
    }

    private static String normalize(String packageName, String name) {
        if (name == null || name.length() == 0) {
            return null;
        }
        if (name.startsWith(".")) {
            return packageName + name;
        }
        if (name.indexOf('.') < 0) {
            return packageName + "." + name;
        }
        return name;
    }

    private static String literal(BinaryXml.Attr attr) {
        if (attr == null) {
            return null;
        }
        if (attr.type == 0x03) {
            return attr.stringValue;
        }
        if (attr.type == 0x01) {
            return null;
        }
        return attr.rawValue;
    }

    private static int reference(BinaryXml.Attr attr) {
        if (attr == null || attr.type != 0x01) {
            return 0;
        }
        return attr.data;
    }

    private static int sdkInt(BinaryXml.Attr attr, int fallback) {
        if (attr == null) {
            return fallback;
        }
        if (attr.type == 0x10 || attr.type == 0x11) {
            return attr.data;
        }
        String value = attr.asString();
        if (value == null) {
            return fallback;
        }
        value = value.trim();
        try {
            return Integer.parseInt(value);
        } catch (Throwable ignored) {
        }
        if ("S".equalsIgnoreCase(value)) {
            return 31;
        }
        if ("R".equalsIgnoreCase(value)) {
            return 30;
        }
        if ("Q".equalsIgnoreCase(value)) {
            return 29;
        }
        if ("P".equalsIgnoreCase(value)) {
            return 28;
        }
        if ("O".equalsIgnoreCase(value)) {
            return 26;
        }
        if ("N".equalsIgnoreCase(value)) {
            return 24;
        }
        return fallback;
    }
}
