package com.xiaofiovo.lspguard.container.container;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Process;

import com.xiaofiovo.lspguard.container.data.GuardStore;
import com.xiaofiovo.lspguard.container.ui.Ui;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Owns imported APKs on disk, their metadata rows, and the ActivityInfo objects handed to
 * ActivityThread when a container activity is launched.
 */
public final class ContainerManager {

    public static final int IMPORT_OK = 0;
    public static final int IMPORT_EXISTS = 1;
    public static final int IMPORT_ERROR = 2;

    private static final String SERVICE_STUB_PREFS = "container_services";
    private static final int SERVICE_STUB_COUNT = 4;

    private static ContainerManager sInstance;

    private final Context mContext;
    private final GuardStore mStore;
    private final File mRoot;
    private final Set<String> mPackages = new HashSet<String>();
    private final Map<String, PackageInfo> mPackageInfoCache = new HashMap<String, PackageInfo>();

    public static final class ImportResult {
        public int status;
        public String message;
        public ContainerApp app;
    }

    private ContainerManager(Context context) {
        mContext = context.getApplicationContext();
        mStore = GuardStore.get(mContext);
        mRoot = new File(mContext.getFilesDir(), "containers");
        if (!mRoot.exists()) {
            mRoot.mkdirs();
        }
        refreshPackages();
    }

    public static synchronized ContainerManager get(Context context) {
        if (sInstance == null) {
            sInstance = new ContainerManager(context);
        }
        return sInstance;
    }

    public Context context() {
        return mContext;
    }

    public List<ContainerApp> list() {
        return mStore.getContainers();
    }

    public ContainerApp find(String packageName) {
        return mStore.getContainer(packageName);
    }

    public boolean isContainerPackage(String packageName) {
        if (packageName == null) {
            return false;
        }
        synchronized (mPackages) {
            if (mPackages.isEmpty()) {
                refreshPackages();
            }
            return mPackages.contains(packageName);
        }
    }

    private void refreshPackages() {
        Set<String> packages = new HashSet<String>();
        for (ContainerApp app : mStore.getContainers()) {
            if (app.packageName != null) {
                packages.add(app.packageName);
            }
        }
        synchronized (mPackages) {
            mPackages.clear();
            mPackages.addAll(packages);
        }
    }

    public File containerRoot(ContainerApp app) {
        return new File(mRoot, safeName(app.packageName));
    }

    public ImportResult importApk(Uri uri, boolean overwrite) {
        ImportResult result = new ImportResult();
        File temp = null;
        try {
            temp = File.createTempFile("import-", ".apk", mContext.getCacheDir());
            copyUri(uri, temp);
            ApkManifest manifest = ApkManifestParser.parse(temp);
            if (mContext.getPackageName().equals(manifest.packageName)) {
                return error(result, "不能导入容器自身");
            }
            if (manifest.splitName != null && manifest.splitName.length() > 0) {
                return error(result, "不支持 split APK（" + manifest.splitName + "）");
            }
            if (!hasEntry(temp, "classes.dex")) {
                return error(result, "APK 中没有 classes.dex（可能是 split 或资源包）");
            }
            if (manifest.launcherActivity == null) {
                return error(result, "没有找到可启动的 Activity");
            }

            ContainerApp existing = mStore.getContainer(manifest.packageName);
            if (existing != null && !overwrite) {
                result.status = IMPORT_EXISTS;
                result.message = manifest.packageName;
                result.app = existing;
                return result;
            }

            ContainerApp app = new ContainerApp();
            app.packageName = manifest.packageName;
            app.versionName = manifest.versionName;
            app.versionCode = manifest.versionCode;
            app.launcherActivity = manifest.launcherActivity;
            app.applicationClass = manifest.applicationName;
            app.minSdk = manifest.minSdk;
            app.targetSdk = manifest.targetSdk;
            app.applicationTheme = manifest.applicationTheme;
            app.activityCount = manifest.activities.size();
            app.permissionCount = manifest.permissions.size();
            StringBuilder permissions = new StringBuilder();
            for (String permission : manifest.permissions) {
                if (permissions.length() > 0) {
                    permissions.append(',');
                }
                permissions.append(permission);
            }
            app.permissions = permissions.toString();
            app.importedTime = System.currentTimeMillis();
            if (existing != null) {
                app.importedTime = existing.importedTime;
                app.lastLaunchTime = existing.lastLaunchTime;
                app.launchCount = existing.launchCount;
            }

            File root = new File(mRoot, safeName(app.packageName));
            if (!root.exists() && !root.mkdirs()) {
                return error(result, "无法创建容器目录");
            }
            File apk = new File(root, "base-" + System.currentTimeMillis() + ".apk");
            File incoming = new File(root, "base.apk.tmp");
            delete(incoming);
            if (!temp.renameTo(incoming)) {
                copyFile(temp, incoming);
            }
            if (!incoming.renameTo(apk)) {
                copyFile(incoming, apk);
                delete(incoming);
            }
            File[] oldApks = root.listFiles();
            if (oldApks != null) {
                for (File old : oldApks) {
                    if (old != null && old.getName().startsWith("base")
                        && !old.getAbsolutePath().equals(apk.getAbsolutePath())) {
                        delete(old);
                    }
                }
            }
            app.apkPath = apk.getAbsolutePath();

            File dataDir = new File(root, "data");
            ensureDir(dataDir);
            ensureDir(new File(dataDir, "files"));
            ensureDir(new File(dataDir, "cache"));
            ensureDir(new File(dataDir, "databases"));
            ensureDir(new File(dataDir, "shared_prefs"));
            File libDir = new File(dataDir, "lib");
            ensureDir(libDir);
            app.dataDir = dataDir.getAbsolutePath();
            app.nativeLibDir = libDir.getAbsolutePath();

            String abi = extractNativeLibs(apk, libDir);
            app.abi = abi;
            app.hasNativeLibs = abi != null;

            ResourcesResult resources = loadResources(manifest, apk);
            app.label = resources.label;
            app.iconPath = resources.iconPath;

            mStore.upsertContainer(app);
            refreshPackages();
            synchronized (mPackageInfoCache) {
                mPackageInfoCache.remove(app.packageName);
            }
            ContainerHooks.evictPackage(app.packageName);
            result.status = IMPORT_OK;
            result.app = app;
            return result;
        } catch (Throwable t) {
            return error(result, messageOf(t));
        } finally {
            if (temp != null) {
                delete(temp);
            }
        }
    }

    public boolean delete(String packageName) {
        ContainerApp app = mStore.getContainer(packageName);
        if (app == null) {
            return false;
        }
        File root = new File(mRoot, safeName(packageName));
        deleteTree(root);
        mStore.deleteContainer(packageName);
        refreshPackages();
        synchronized (mPackageInfoCache) {
            mPackageInfoCache.remove(packageName);
        }
        ContainerHooks.evictPackage(packageName);
        return true;
    }

    public Intent buildLaunchIntent(ContainerApp app) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setComponent(new ComponentName(app.packageName, app.launcherActivity));
        return intent;
    }

    public void launch(Context context, ContainerApp app) {
        Intent intent = buildLaunchIntent(app);
        if (!(context instanceof android.app.Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        context.startActivity(intent);
        mStore.touchContainerLaunch(app.packageName);
        ContainerRuntime.setCurrentPackage(app.packageName);
    }

    public ActivityInfo loadActivityInfo(String packageName, String className) {
        ContainerApp app = mStore.getContainer(packageName);
        if (app == null) {
            return null;
        }
        PackageInfo packageInfo = loadPackageInfo(app);
        ApplicationInfo applicationInfo = buildApplicationInfo(app, packageInfo);
        ActivityInfo activityInfo = null;
        if (packageInfo != null && packageInfo.activities != null) {
            for (ActivityInfo info : packageInfo.activities) {
                if (info != null && className.equals(info.name)) {
                    activityInfo = info;
                    break;
                }
            }
        }
        if (activityInfo == null) {
            activityInfo = new ActivityInfo();
            activityInfo.name = className;
            activityInfo.launchMode = 0;
            activityInfo.configChanges = 0;
            activityInfo.screenOrientation = -1;
        }
        activityInfo.applicationInfo = applicationInfo;
        activityInfo.packageName = app.packageName;
        activityInfo.enabled = true;
        if (activityInfo.theme == 0) {
            activityInfo.theme = app.applicationTheme;
        }
        if (activityInfo.processName == null) {
            activityInfo.processName = app.packageName;
        }
        return activityInfo;
    }

    public ServiceInfo loadServiceInfo(String packageName, String className) {
        ContainerApp app = mStore.getContainer(packageName);
        if (app == null) {
            return null;
        }
        PackageInfo packageInfo = loadPackageInfo(app);
        ApplicationInfo applicationInfo = buildApplicationInfo(app, packageInfo);
        ServiceInfo serviceInfo = null;
        if (packageInfo != null && packageInfo.services != null) {
            for (ServiceInfo info : packageInfo.services) {
                if (info != null && className.equals(info.name)) {
                    serviceInfo = info;
                    break;
                }
            }
        }
        if (serviceInfo == null) {
            serviceInfo = new ServiceInfo();
            serviceInfo.name = className;
        }
        serviceInfo.applicationInfo = applicationInfo;
        serviceInfo.packageName = app.packageName;
        serviceInfo.enabled = true;
        if (serviceInfo.processName == null) {
            serviceInfo.processName = app.packageName;
        }
        return serviceInfo;
    }

    public String serviceStubClass(String packageName, String className) {
        for (int i = 0; i < SERVICE_STUB_COUNT; i++) {
            String stub = StubService.class.getName() + i;
            String[] target = resolveServiceStub(stub);
            if (target == null || (packageName.equals(target[0]) && className.equals(target[1]))) {
                return stub;
            }
        }
        int index = Math.abs((packageName + "#" + className).hashCode()) % SERVICE_STUB_COUNT;
        return StubService.class.getName() + index;
    }

    public void registerServiceStub(String stubClass, String packageName, String className) {
        mContext.getSharedPreferences(SERVICE_STUB_PREFS, Context.MODE_PRIVATE)
            .edit().putString(stubClass, packageName + "|" + className).apply();
    }

    public String[] resolveServiceStub(String stubClass) {
        String value = mContext.getSharedPreferences(SERVICE_STUB_PREFS, Context.MODE_PRIVATE)
            .getString(stubClass, null);
        if (value == null) {
            return null;
        }
        int split = value.indexOf('|');
        if (split <= 0 || split >= value.length() - 1) {
            return null;
        }
        return new String[]{value.substring(0, split), value.substring(split + 1)};
    }

    public PackageInfo loadPackageInfo(ContainerApp app) {        synchronized (mPackageInfoCache) {
            PackageInfo cached = mPackageInfoCache.get(app.packageName);
            if (cached != null) {
                return cached;
            }
        }
        PackageInfo info = null;
        try {
            int flags = PackageManager.GET_ACTIVITIES
                | PackageManager.GET_PERMISSIONS
                | PackageManager.GET_META_DATA
                | PackageManager.GET_SERVICES
                | PackageManager.GET_PROVIDERS
                | PackageManager.GET_RECEIVERS;
            info = mContext.getPackageManager()
                .getPackageArchiveInfo(app.apkPath, flags);
        } catch (Throwable ignored) {
        }
        if (info == null) {
            info = new PackageInfo();
            info.packageName = app.packageName;
            info.versionName = app.versionName;
            info.versionCode = (int) app.versionCode;
            info.applicationInfo = new ApplicationInfo();
            info.applicationInfo.packageName = app.packageName;
        }
        synchronized (mPackageInfoCache) {
            mPackageInfoCache.put(app.packageName, info);
        }
        return info;
    }

    public ApplicationInfo buildApplicationInfo(ContainerApp app, PackageInfo packageInfo) {
        ApplicationInfo info = packageInfo != null && packageInfo.applicationInfo != null
            ? packageInfo.applicationInfo : new ApplicationInfo();
        info.packageName = app.packageName;
        info.sourceDir = app.apkPath;
        info.publicSourceDir = app.apkPath;
        info.dataDir = app.dataDir;
        info.nativeLibraryDir = app.nativeLibDir;
        info.uid = Process.myUid();
        info.flags |= ApplicationInfo.FLAG_HAS_CODE;
        if (app.applicationClass != null) {
            info.className = app.applicationClass;
        }
        info.processName = app.packageName;
        info.taskAffinity = app.packageName;
        info.theme = app.applicationTheme;
        info.minSdkVersion = app.minSdk;
        info.targetSdkVersion = app.targetSdk;
        info.enabled = true;
        try {
            info.splitSourceDirs = null;
            info.splitPublicSourceDirs = null;
        } catch (Throwable ignored) {
        }
        return info;
    }

    private ResourcesResult loadResources(ApkManifest manifest, File apk) {
        ResourcesResult result = new ResourcesResult();
        result.label = manifest.applicationLabel;
        try {
            android.content.res.Resources resources =
                ApkResources.load(mContext, manifest.packageName, apk.getAbsolutePath());
            if (result.label == null || result.label.length() == 0) {
                result.label = ApkResources.label(resources, manifest.applicationLabelRes,
                    manifest.packageName);
            }
            Drawable drawable = ApkResources.drawable(resources, manifest.applicationIconRes);
            if (drawable != null) {
                Bitmap bitmap = Ui.drawableToBitmap(drawable);
                if (bitmap != null) {
                    int size = Math.min(192, Math.max(bitmap.getWidth(), bitmap.getHeight()));
                    if (size > 0 && (bitmap.getWidth() != size || bitmap.getHeight() != size)) {
                        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, size, size, true);
                        if (scaled != bitmap) {
                            bitmap.recycle();
                            bitmap = scaled;
                        }
                    }
                    File icon = new File(containerRootFor(manifest.packageName), "icon.png");
                    FileOutputStream output = new FileOutputStream(icon);
                    try {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
                    } finally {
                        output.close();
                    }
                    bitmap.recycle();
                    result.iconPath = icon.getAbsolutePath();
                }
            }
        } catch (Throwable ignored) {
        }
        if (result.label == null || result.label.length() == 0) {
            result.label = manifest.packageName;
        }
        return result;
    }

    private File containerRootFor(String packageName) {
        File root = new File(mRoot, safeName(packageName));
        ensureDir(root);
        return root;
    }

    private static final class ResourcesResult {
        String label;
        String iconPath;
    }

    private String extractNativeLibs(File apk, File libDir) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(apk);
            String selected = null;
            for (String abi : Build.SUPPORTED_ABIS) {
                String prefix = "lib/" + abi + "/";
                java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (!entry.isDirectory() && entry.getName().startsWith(prefix)
                        && entry.getName().endsWith(".so")) {
                        selected = abi;
                        break;
                    }
                }
                if (selected != null) {
                    break;
                }
            }
            if (selected == null) {
                return null;
            }
            String prefix = "lib/" + selected + "/";
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            boolean extracted = false;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().startsWith(prefix)
                    || !entry.getName().endsWith(".so")) {
                    continue;
                }
                String name = entry.getName().substring(prefix.length());
                if (name.indexOf('/') >= 0) {
                    continue;
                }
                File out = new File(libDir, name);
                InputStream input = zip.getInputStream(entry);
                FileOutputStream output = new FileOutputStream(out);
                try {
                    copy(input, output);
                } finally {
                    try {
                        input.close();
                    } catch (Throwable ignored) {
                    }
                    try {
                        output.close();
                    } catch (Throwable ignored) {
                    }
                }
                extracted = true;
            }
            return extracted ? selected : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (zip != null) {
                try {
                    zip.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private boolean hasEntry(File apk, String name) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(apk);
            return zip.getEntry(name) != null;
        } catch (Throwable t) {
            return false;
        } finally {
            if (zip != null) {
                try {
                    zip.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void copyUri(Uri uri, File target) throws Exception {
        InputStream input = mContext.getContentResolver().openInputStream(uri);
        if (input == null) {
            throw new IllegalArgumentException("无法读取所选文件");
        }
        FileOutputStream output = new FileOutputStream(target);
        try {
            copy(input, output);
        } finally {
            try {
                input.close();
            } catch (Throwable ignored) {
            }
            try {
                output.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void copy(InputStream input, OutputStream output) throws Exception {
        byte[] buffer = new byte[65536];
        int count;
        while ((count = input.read(buffer)) > 0) {
            output.write(buffer, 0, count);
        }
    }

    private static void copyFile(File from, File to) throws Exception {
        FileInputStream input = new FileInputStream(from);
        FileOutputStream output = new FileOutputStream(to);
        try {
            copy(input, output);
        } finally {
            try {
                input.close();
            } catch (Throwable ignored) {
            }
            try {
                output.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void ensureDir(File dir) {
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    private static void delete(File file) {
        try {
            if (file != null && file.exists()) {
                file.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteTree(child);
            }
        }
        file.delete();
    }

    private static String safeName(String packageName) {
        if (packageName == null) {
            return "unknown";
        }
        return packageName.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static ImportResult error(ImportResult result, String message) {
        result.status = IMPORT_ERROR;
        result.message = message;
        return result;
    }

    private static String messageOf(Throwable t) {
        String message = t.getMessage();
        if (message == null || message.length() == 0) {
            message = t.getClass().getSimpleName();
        }
        return message;
    }
}
