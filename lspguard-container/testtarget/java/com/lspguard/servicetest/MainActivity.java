package com.lspguard.servicetest;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class MainActivity extends Activity {

    private TextView mStatus;
    private TestService mService;
    private boolean mBound;

    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            TestService.LocalBinder binder = (TestService.LocalBinder) service;
            mService = binder.service();
            mBound = true;
            status("connected: " + mService.message());
            Log.i(TestService.TAG, "onServiceConnected " + name);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mService = null;
            mBound = false;
            status("disconnected: " + name);
            Log.i(TestService.TAG, "onServiceDisconnected " + name);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Service Test");
        title.setTextSize(22);
        root.addView(title);

        mStatus = new TextView(this);
        mStatus.setTextSize(14);
        mStatus.setPadding(0, pad / 2, 0, pad);
        status("idle");
        root.addView(mStatus);

        add(root, "startService", new Runnable() {
            @Override
            public void run() {
                Intent intent = new Intent(MainActivity.this, TestService.class);
                intent.putExtra("msg", "from-activity");
                startService(intent);
                status("startService called");
            }
        });
        add(root, "bindService", new Runnable() {
            @Override
            public void run() {
                Intent intent = new Intent(MainActivity.this, TestService.class);
                intent.putExtra("msg", "bind-from-activity");
                bindService(intent, mConnection, Context.BIND_AUTO_CREATE);
                status("bindService called");
            }
        });
        add(root, "unbindService", new Runnable() {
            @Override
            public void run() {
                if (mBound) {
                    unbindService(mConnection);
                    mBound = false;
                    status("unbindService called");
                } else {
                    status("not bound");
                }
            }
        });
        add(root, "stopService", new Runnable() {
            @Override
            public void run() {
                stopService(new Intent(MainActivity.this, TestService.class));
                status("stopService called");
            }
        });
        add(root, "call binder", new Runnable() {
            @Override
            public void run() {
                status(mService == null ? "not bound" : mService.message());
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void add(LinearLayout root, String text, final Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        root.addView(button);
    }

    private void status(String text) {
        if (mStatus != null) {
            mStatus.setText(text);
        }
        Log.i(TestService.TAG, "status: " + text);
    }
}
