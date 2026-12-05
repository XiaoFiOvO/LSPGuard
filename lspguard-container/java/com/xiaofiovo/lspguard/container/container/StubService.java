package com.xiaofiovo.lspguard.container.container;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/**
 * Reserved stub for the next stage (target services). Declared in the manifest now so the
 * component plumbing is ready.
 */
public final class StubService extends Service {

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
