package com.xiaofiovo.lspguard.container;

import android.app.Application;

import com.xiaofiovo.lspguard.container.container.ContainerCrashHandler;
import com.xiaofiovo.lspguard.container.container.ContainerHooks;
import com.xiaofiovo.lspguard.container.container.ContainerManager;
import com.xiaofiovo.lspguard.container.data.GuardStore;
import com.xiaofiovo.lspguard.container.data.GuardNotifier;

public final class ContainerApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        GuardStore.get(this);
        GuardNotifier.ensureChannel(this);
        ContainerManager.get(this);
        ContainerCrashHandler.install(this);
        ContainerHooks.install(this);
    }
}
