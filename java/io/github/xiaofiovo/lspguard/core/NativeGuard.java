package io.github.xiaofiovo.lspguard.core;

import android.content.Context;
import android.os.Build;

import de.robv.android.xposed.XposedBridge;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class NativeGuard {

    private static volatile boolean sLoaded;
    private static volatile boolean sInstalled;

    private NativeGuard() {
    }

    public static synchronized boolean ensureLoaded(Context context) {
        if (sLoaded) {
            return true;
        }
        if (context == null) {
            return false;
        }
        try {
            String abi = Build.SUPPORTED_ABIS[0];
            XposedBridge.log("LSPGuard: native abi=" + abi);
            byte[] data = readAsset(abi);
            if (data == null || data.length == 0) {
                XposedBridge.log("LSPGuard: native asset missing for " + abi);
                return false;
            }
            File dir = new File(context.getCacheDir(), "lspguard-native");
            if (!dir.exists() && !dir.mkdirs()) {
                XposedBridge.log("LSPGuard: native cache dir failed");
                return false;
            }
            File lib = new File(dir, "liblspguard-" + abi + ".so");
            FileOutputStream output = new FileOutputStream(lib);
            try {
                output.write(data);
            } finally {
                output.close();
            }
            System.load(lib.getAbsolutePath());
            sLoaded = true;
            XposedBridge.log("LSPGuard: native loaded " + lib.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: native load failed");
            XposedBridge.log(t);
            return false;
        }
    }

    private static byte[] readAsset(String abi) {
        String name = "assets/native/" + abi + "/liblspguard.so";
        InputStream input = null;
        ZipFile zip = null;
        try {
            input = NativeGuard.class.getClassLoader().getResourceAsStream(name);
            if (input == null) {
                URL url = NativeGuard.class.getProtectionDomain().getCodeSource().getLocation();
                File apk = new File(url.toURI());
                zip = new ZipFile(apk);
                ZipEntry entry = zip.getEntry(name);
                if (entry != null) {
                    input = zip.getInputStream(entry);
                }
            }
            if (input == null) {
                return null;
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) > 0) {
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: native asset read failed");
            XposedBridge.log(t);
            return null;
        } finally {
            try {
                if (input != null) {
                    input.close();
                }
            } catch (Throwable ignored) {
            }
            try {
                if (zip != null) {
                    zip.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public static boolean isLoaded() {
        return sLoaded;
    }

    public static synchronized void install() {
        if (!sLoaded || sInstalled) {
            return;
        }
        try {
            installNative();
            sInstalled = true;
            XposedBridge.log("LSPGuard: native handlers installed");
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: native install failed");
            XposedBridge.log(t);
        }
    }

    public static native boolean installNative();

    public static native int runProtected(Runnable runnable);

    public static native int lastSignal();

    public static native void setRecoveryEnabled(boolean enabled);

    public static native void crashForTest();
}
