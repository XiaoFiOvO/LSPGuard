package com.xiaofiovo.lspguard.container.container;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/**
 * Stub service pool base. The Binder proxy maps target services onto StubService0..3; the
 * client-side hook then replaces CreateServiceData.info/intent with the target values.
 */
public class StubService extends Service {

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
