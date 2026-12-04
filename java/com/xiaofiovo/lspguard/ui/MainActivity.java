package com.xiaofiovo.lspguard.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.UpdateChecker;
import com.xiaofiovo.lspguard.data.GuardNotifier;
import com.xiaofiovo.lspguard.data.GuardStore;

public final class MainActivity extends Activity {

    private static int sPendingTab = -1;

    private FrameLayout mContent;
    private LinearLayout mTopBar;
    private LinearLayout mBottomNav;
    private View mNavHome;
    private View mNavRecords;
    private View mNavApps;
    private View mNavScope;
    private View mNavSettings;
    private TextView mSubtitle;
    private RecordsPage mRecordsPage;
    private View mDivider;
    private Context mUiContext;
    private boolean mWatch;
    private boolean mForceRound;
    private TextView[] mWatchTabs;

    private View[] mNavPills;
    private ImageView[] mNavIcons;
    private TextView[] mNavLabels;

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
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLanguage.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        boolean forceWatch = getIntent() != null
            && getIntent().getBooleanExtra("force_watch", false);
        mForceRound = forceWatch && getIntent().getBooleanExtra("force_round", false);
        if (forceWatch) {
            Configuration configuration =
                new Configuration(getResources().getConfiguration());
            configuration.uiMode = (configuration.uiMode & ~Configuration.UI_MODE_TYPE_MASK)
                | Configuration.UI_MODE_TYPE_WATCH;
            if (mForceRound) {
                configuration.screenLayout |= Configuration.SCREENLAYOUT_ROUND_YES;
            }
            Context watchContext = createConfigurationContext(configuration);
            mUiContext = watchContext;
            View watchRoot = LayoutInflater.from(watchContext)
                .inflate(R.layout.activity_main, null);
            setContentView(watchRoot);
        } else {
            mUiContext = this;
            setContentView(R.layout.activity_main);
        }

        GuardNotifier.ensureChannel(this);
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }

        View root = findViewById(R.id.root);
        mWatch = isWatchMode() || forceWatch;
        mTopBar = findViewById(R.id.top_bar);
        mBottomNav = findViewById(R.id.bottom_nav);
        mContent = findViewById(R.id.content);
        mSubtitle = findViewById(R.id.top_subtitle);
        mDivider = findViewById(R.id.nav_divider);
        mNavHome = findViewById(R.id.nav_home);
        mNavRecords = findViewById(R.id.nav_records);
        mNavApps = findViewById(R.id.nav_apps);
        mNavScope = findViewById(R.id.nav_scope);
        mNavSettings = findViewById(R.id.nav_settings);

        mNavPills = new View[]{
            findViewById(R.id.nav_home_pill),
            findViewById(R.id.nav_records_pill),
            findViewById(R.id.nav_apps_pill),
            findViewById(R.id.nav_scope_pill),
            findViewById(R.id.nav_settings_pill)
        };
        mNavIcons = new ImageView[]{
            findViewById(R.id.nav_home_icon),
            findViewById(R.id.nav_records_icon),
            findViewById(R.id.nav_apps_icon),
            findViewById(R.id.nav_scope_icon),
            findViewById(R.id.nav_settings_icon)
        };
        mNavLabels = new TextView[]{
            findViewById(R.id.nav_home_label),
            findViewById(R.id.nav_records_label),
            findViewById(R.id.nav_apps_label),
            findViewById(R.id.nav_scope_label),
            findViewById(R.id.nav_settings_label)
        };

        Insets.apply(this, root, mTopBar, mBottomNav, mContent);
        applyResponsiveLayout();

        mRecordsPage = new RecordsPage(this);
        mPages = new Page[]{
            new HomePage(this),
            mRecordsPage,
            new AppsPage(this),
            new ScopePage(this),
            new SettingsPage(this)
        };

        if (mNavHome != null) {
            mNavHome.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    selectTab(0);
                }
            });
            mNavRecords.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    mRecordsPage.clearPackageFilter();
                    selectTab(1);
                }
            });
            mNavApps.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    selectTab(2);
                }
            });
            mNavScope.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    selectTab(3);
                }
            });
            mNavSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    selectTab(4);
                }
            });
        } else {
            setupWatchTabs();
        }

        int start = sPendingTab;
        sPendingTab = -1;
        selectTab(start >= 0 && start < mPages.length ? start : 0);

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

    private boolean isWatchMode() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)
            == Configuration.UI_MODE_TYPE_WATCH;
    }

    private void setupWatchTabs() {
        mWatchTabs = new TextView[]{
            findViewById(R.id.watch_tab_home),
            findViewById(R.id.watch_tab_records),
            findViewById(R.id.watch_tab_apps),
            findViewById(R.id.watch_tab_scope),
            findViewById(R.id.watch_tab_settings)
        };
        for (int i = 0; i < mWatchTabs.length; i++) {
            final int index = i;
            if (mWatchTabs[i] == null) {
                continue;
            }
            mWatchTabs[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (index == 1) {
                        mRecordsPage.clearPackageFilter();
                    }
                    selectTab(index);
                }
            });
        }
    }

    private void applyResponsiveLayout() {
        if (mWatch) {
            boolean round = mForceRound || (Build.VERSION.SDK_INT >= 23
                && getResources().getConfiguration().isScreenRound());
            int side = Ui.dp(this, round ? 10 : 4);
            mContent.setPadding(side, 0, side, 0);
            mContent.setClipToPadding(false);
            return;
        }
        if (getResources().getConfiguration().smallestScreenWidthDp >= 600) {
            int width = Math.min(getResources().getDisplayMetrics().widthPixels,
                Ui.dp(this, 840));
            centerWidth(mTopBar, width);
            centerWidth(mContent, width);
            if (mDivider != null) {
                centerWidth(mDivider, width);
            }
            if (mBottomNav != null) {
                centerWidth(mBottomNav, width);
            }
        }
    }

    private void centerWidth(View view, int width) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams linear = (LinearLayout.LayoutParams) params;
            linear.width = width;
            linear.gravity = Gravity.CENTER_HORIZONTAL;
            view.setLayoutParams(linear);
        }
    }

    public Context uiContext() {
        return mUiContext == null ? this : mUiContext;
    }

    public static void setPendingTab(int index) {
        sPendingTab = index;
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
        if (mWatch && mWatchTabs != null) {
            for (int i = 0; i < mWatchTabs.length; i++) {
                if (mWatchTabs[i] != null) {
                    ThemeManager.applyWatchTab(mWatchTabs[i], mCurrent == i);
                }
            }
        } else {
            for (int i = 0; i < mNavPills.length; i++) {
                ThemeManager.applyNavItem(mNavPills[i], mNavIcons[i], mNavLabels[i],
                    mCurrent == i);
            }
        }
        if (mCurrent == 0) {
            mSubtitle.setText(R.string.app_subtitle);
        } else if (mCurrent == 1) {
            mSubtitle.setText(R.string.records_subtitle);
        } else if (mCurrent == 2) {
            mSubtitle.setText(R.string.apps_subtitle);
        } else if (mCurrent == 3) {
            mSubtitle.setText(R.string.scope_subtitle);
        } else {
            mSubtitle.setText(R.string.settings_subtitle);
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

    public void openAppRecords(String packageName, String label) {
        mRecordsPage.setPackageFilter(packageName, label);
        selectTab(1);
    }

    public GuardStore store() {
        return GuardStore.get(this);
    }
}
