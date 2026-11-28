package io.github.xiaofiovo.lspguard.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import io.github.xiaofiovo.lspguard.R;
import io.github.xiaofiovo.lspguard.core.UpdateChecker;
import io.github.xiaofiovo.lspguard.data.GuardNotifier;
import io.github.xiaofiovo.lspguard.data.GuardStore;

public final class MainActivity extends Activity {

    private FrameLayout mContent;
    private LinearLayout mTopBar;
    private LinearLayout mBottomNav;
    private View mNavHome;
    private View mNavRecords;
    private View mNavScope;
    private TextView mSubtitle;

    private Page[] mPages;
    private int mCurrent = -1;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mPoll = new Runnable() {
        @Override
        public void run() {
            refreshCurrent();
            mHandler.postDelayed(this, 2000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        GuardNotifier.ensureChannel(this);
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }

        View root = findViewById(R.id.root);
        mTopBar = findViewById(R.id.top_bar);
        mBottomNav = findViewById(R.id.bottom_nav);
        mContent = findViewById(R.id.content);
        mSubtitle = findViewById(R.id.top_subtitle);
        mNavHome = findViewById(R.id.nav_home);
        mNavRecords = findViewById(R.id.nav_records);
        mNavScope = findViewById(R.id.nav_scope);

        Insets.apply(this, root, mTopBar, mBottomNav, mContent);

        mPages = new Page[]{new HomePage(this), new RecordsPage(this), new ScopePage(this)};

        mNavHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                selectTab(0);
            }
        });
        mNavRecords.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                selectTab(1);
            }
        });
        mNavScope.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                selectTab(2);
            }
        });

        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Sheet.showSettings(MainActivity.this);
            }
        });

        selectTab(0);

        GuardStore store = store();
        long lastCheck = store.getLastUpdateCheck();
        if (System.currentTimeMillis() - lastCheck > 24L * 60L * 60L * 1000L) {
            store.setLastUpdateCheck(System.currentTimeMillis());
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    checkForUpdates(false);
                }
            }, 1500L);
        }
    }

    public void selectTab(int index) {
        if (index < 0 || index >= mPages.length || index == mCurrent) {
            if (index == mCurrent) {
                mPages[index].refresh();
            }
            return;
        }
        mCurrent = index;
        View pageView = mPages[index].getView();
        ViewGroup parent = (ViewGroup) pageView.getParent();
        if (parent != null) {
            parent.removeView(pageView);
        }
        mContent.removeAllViews();
        mContent.addView(pageView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        mPages[index].refresh();
        updateNavigation();
    }

    private void updateNavigation() {
        mNavHome.setSelected(mCurrent == 0);
        mNavRecords.setSelected(mCurrent == 1);
        mNavScope.setSelected(mCurrent == 2);
        if (mCurrent == 0) {
            mSubtitle.setText(R.string.app_subtitle);
        } else if (mCurrent == 1) {
            mSubtitle.setText(R.string.records_subtitle);
        } else {
            mSubtitle.setText(R.string.scope_subtitle);
        }
    }

    private void refreshCurrent() {
        if (mPages != null && mCurrent >= 0 && mCurrent < mPages.length) {
            mPages[mCurrent].refresh();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        mHandler.removeCallbacks(mPoll);
        mHandler.post(mPoll);
    }

    @Override
    protected void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mPoll);
    }

    public void openLsposed() {
        try {
            Intent intent = getPackageManager().getLaunchIntentForPackage("org.lsposed.manager");
            if (intent == null) {
                intent = getPackageManager().getLaunchIntentForPackage("org.lsposed.manager.debug");
            }
            if (intent != null) {
                startActivity(intent);
                return;
            }
        } catch (Throwable ignored) {
        }
        Ui.toast(this, R.string.open_lsposed_failed);
    }

    public void checkForUpdates(final boolean manual) {
        if (!UpdateChecker.isConfigured()) {
            if (manual) {
                Toast.makeText(this, R.string.update_not_configured, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (manual) {
            Toast.makeText(this, R.string.update_checking, Toast.LENGTH_SHORT).show();
        }
        UpdateChecker.check(new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.UpdateInfo info, String error) {
                if (error != null) {
                    if (manual) {
                        Toast.makeText(MainActivity.this,
                            getString(R.string.update_failed, error),
                            Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                String current = currentVersion();
                if (info != null && UpdateChecker.isNewer(info.version, current)) {
                    showUpdateDialog(info);
                } else if (manual) {
                    Toast.makeText(MainActivity.this, R.string.update_latest,
                        Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private String currentVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return UpdateChecker.FALLBACK_VERSION;
        }
    }

    private void showUpdateDialog(final UpdateChecker.UpdateInfo info) {
        String notes = info.notes == null ? "" : info.notes;
        new AlertDialog.Builder(this)
            .setTitle(getString(R.string.update_available_title, info.version))
            .setMessage(getString(R.string.update_available_message, info.version, notes))
            .setPositiveButton(R.string.update_open, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.url)));
                    } catch (Throwable t) {
                        Ui.toast(MainActivity.this, R.string.update_open_failed);
                    }
                }
            })
            .setNegativeButton(R.string.update_later, null)
            .show();
    }

    public GuardStore store() {
        return GuardStore.get(this);
    }
}
