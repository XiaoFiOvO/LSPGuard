package io.github.xiaofiovo.lspguard;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import io.github.xiaofiovo.lspguard.core.CrashGuard;

public final class ModuleEntry implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam == null || lpparam.packageName == null) {
            return;
        }
        if ("android".equals(lpparam.packageName) || "io.github.xiaofiovo.lspguard".equals(lpparam.packageName)) {
            return;
        }
        try {
            XposedBridge.log("LSPGuard: entry " + lpparam.packageName);
            CrashGuard.install(lpparam);
        } catch (Throwable t) {
            XposedBridge.log("LSPGuard: install failed for " + lpparam.packageName);
            XposedBridge.log(t);
        }
    }
}
