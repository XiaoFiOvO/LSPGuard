package com.lspguard.servicetest;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;

public final class TestService extends Service {

    static final String TAG = "ServiceTest";

    private final IBinder mBinder = new LocalBinder();

    public final class LocalBinder extends Binder {
        public TestService service() {
            return TestService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        log("onCreate package=" + getPackageName() + " pid=" + android.os.Process.myPid()
            + " dataDir=" + getFilesDir());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        log("onStartCommand extra=" + (intent == null ? "null"
            : intent.getStringExtra("msg")) + " startId=" + startId);
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        log("onBind extra=" + (intent == null ? "null" : intent.getStringExtra("msg")));
        return mBinder;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        log("onUnbind");
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        log("onDestroy");
        super.onDestroy();
    }

    public String message() {
        return "service alive pid=" + android.os.Process.myPid();
    }

    private void log(String message) {
        Log.i(TAG, message);
        try {
            File file = new File(getFilesDir(), "service.log");
            FileOutputStream output = new FileOutputStream(file, true);
            output.write((System.currentTimeMillis() + " " + message + "\n").getBytes("UTF-8"));
            output.close();
        } catch (Throwable ignored) {
        }
    }
}
