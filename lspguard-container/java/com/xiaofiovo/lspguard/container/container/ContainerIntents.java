package com.xiaofiovo.lspguard.container.container;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/**
 * Shared Intent rewriting for the Binder proxies and Instrumentation hook.
 */
public final class ContainerIntents {

    private ContainerIntents() {
    }

    public static Intent activityStub(Context context, Intent intent) {
        if (context == null || intent == null || intent.getSelector() != null) {
            return intent;
        }
        ComponentName component = intent.getComponent();
        String packageName = component != null
            ? component.getPackageName() : intent.getPackage();
        if (packageName == null) {
            return intent;
        }
        try {
            ContainerManager manager = ContainerManager.get(context);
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
            return stub(context, intent, packageName, component.getClassName(),
                StubActivity.class.getName());
        } catch (Throwable ignored) {
            return intent;
        }
    }

    public static Intent serviceStub(Context context, Intent intent) {
        if (context == null || intent == null) {
            return intent;
        }
        ComponentName component = intent.getComponent();
        if (component == null) {
            return intent;
        }
        String packageName = component.getPackageName();
        try {
            ContainerManager manager = ContainerManager.get(context);
            if (!manager.isContainerPackage(packageName)) {
                return intent;
            }
            String stubClass = manager.serviceStubClass(packageName, component.getClassName());
            manager.registerServiceStub(stubClass, packageName, component.getClassName());
            return stub(context, intent, packageName, component.getClassName(), stubClass);
        } catch (Throwable ignored) {
            return intent;
        }
    }

    private static Intent stub(Context context, Intent intent, String packageName,
                               String className, String stubClass) {
        Intent original = new Intent(intent);
        Intent stub = new Intent(intent);
        stub.setComponent(new ComponentName(context.getPackageName(), stubClass));
        stub.putExtra(StubActivity.EXTRA_ORIGINAL_INTENT, original);
        stub.putExtra(StubActivity.EXTRA_TARGET_PACKAGE, packageName);
        stub.putExtra(StubActivity.EXTRA_TARGET_CLASS, className);
        return stub;
    }

    public static Intent original(Intent stub) {
        if (stub == null) {
            return null;
        }
        try {
            Intent original = stub.getParcelableExtra(StubActivity.EXTRA_ORIGINAL_INTENT);
            if (original != null) {
                return original;
            }
        } catch (Throwable ignored) {
        }
        String packageName = stub.getStringExtra(StubActivity.EXTRA_TARGET_PACKAGE);
        String className = stub.getStringExtra(StubActivity.EXTRA_TARGET_CLASS);
        if (packageName == null || className == null) {
            return null;
        }
        Intent intent = new Intent();
        intent.fillIn(stub, 0);
        if (stub.getExtras() != null) {
            intent.putExtras(stub);
        }
        intent.setComponent(new ComponentName(packageName, className));
        intent.removeExtra(StubActivity.EXTRA_ORIGINAL_INTENT);
        intent.removeExtra(StubActivity.EXTRA_TARGET_PACKAGE);
        intent.removeExtra(StubActivity.EXTRA_TARGET_CLASS);
        return intent;
    }

    public static String targetPackage(Intent stub) {
        if (stub == null) {
            return null;
        }
        String packageName = stub.getStringExtra(StubActivity.EXTRA_TARGET_PACKAGE);
        if (packageName != null) {
            return packageName;
        }
        ComponentName component = stub.getComponent();
        return component == null ? null : component.getPackageName();
    }

    public static String targetClass(Intent stub) {
        if (stub == null) {
            return null;
        }
        String className = stub.getStringExtra(StubActivity.EXTRA_TARGET_CLASS);
        if (className != null) {
            return className;
        }
        ComponentName component = stub.getComponent();
        return component == null ? null : component.getClassName();
    }

    public static boolean isStubService(String className) {
        return className != null
            && className.startsWith(StubService.class.getName());
    }
}
