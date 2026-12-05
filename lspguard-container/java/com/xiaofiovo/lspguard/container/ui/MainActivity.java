package com.xiaofiovo.lspguard.container.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.container.ContainerApp;
import com.xiaofiovo.lspguard.container.container.ContainerManager;
import com.xiaofiovo.lspguard.container.container.ContainerRuntime;
import com.xiaofiovo.lspguard.container.data.GuardStore;

public final class MainActivity extends Activity {

    private static final int REQUEST_IMPORT = 1001;
    private static int sPendingTab = -1;

    private FrameLayout mContent;
    private LinearLayout mTopBar;
    private LinearLayout mBottomNav;
    private TextView mSubtitle;
    private View mNavContainers;
    private View mNavRecords;
    private View[] mNavPills;
    private ImageView[] mNavIcons;
    private TextView[] mNavLabels;
    private Context mUiContext;

    private Page[] mPages;
    private ContainerAppsPage mAppsPage;
    private RecordsPage mRecordsPage;
    private int mCurrent = -1;
    private boolean mImporting;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLanguage.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.init(this);
        mUiContext = this;
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.root);
        mTopBar = findViewById(R.id.top_bar);
        mBottomNav = findViewById(R.id.bottom_nav);
        mContent = findViewById(R.id.content);
        mSubtitle = findViewById(R.id.top_subtitle);
        mNavContainers = findViewById(R.id.nav_containers);
        mNavRecords = findViewById(R.id.nav_records);

        mNavPills = new View[]{
            findViewById(R.id.nav_containers_pill),
            findViewById(R.id.nav_records_pill)
        };
        mNavIcons = new ImageView[]{
            findViewById(R.id.nav_containers_icon),
            findViewById(R.id.nav_records_icon)
        };
        mNavLabels = new TextView[]{
            findViewById(R.id.nav_containers_label),
            findViewById(R.id.nav_records_label)
        };

        Insets.apply(this, root, mTopBar, mBottomNav, mContent);

        mAppsPage = new ContainerAppsPage(this);
        mRecordsPage = new RecordsPage(this);
        mPages = new Page[]{mAppsPage, mRecordsPage};

        mNavContainers.setOnClickListener(new View.OnClickListener() {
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

        int start = sPendingTab;
        sPendingTab = -1;
        selectTab(start >= 0 && start < mPages.length ? start : 0);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        String crashPackage = intent.getStringExtra(ContainerRuntime.EXTRA_CRASH_PACKAGE);
        if (crashPackage == null || crashPackage.length() == 0) {
            return;
        }
        intent.removeExtra(ContainerRuntime.EXTRA_CRASH_PACKAGE);
        String label = Ui.appName(this, crashPackage);
        Toast.makeText(this, getString(R.string.crash_recovered, label),
            Toast.LENGTH_LONG).show();
        if (mAppsPage != null) {
            mAppsPage.refresh();
        }
    }

    public void selectTab(int index) {
        if (index < 0 || index >= mPages.length) {
            return;
        }
        if (index == mCurrent) {
            mPages[index].refresh();
            return;
        }
        mCurrent = index;
        View pageView = mPages[index].getView();
        View parent = pageView.getParent() == null ? null : (View) pageView.getParent();
        if (parent instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) parent).removeView(pageView);
        }
        mContent.removeAllViews();
        mContent.addView(pageView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        mPages[index].refresh();
        updateNavigation();
    }

    private void updateNavigation() {
        for (int i = 0; i < mNavPills.length; i++) {
            ThemeManager.applyNavItem(mNavPills[i], mNavIcons[i], mNavLabels[i],
                mCurrent == i);
        }
        if (mCurrent == 0) {
            mSubtitle.setText(R.string.app_subtitle);
        } else {
            mSubtitle.setText(R.string.records_subtitle);
        }
    }

    public void refreshCurrent() {
        if (mPages != null && mCurrent >= 0 && mCurrent < mPages.length) {
            mPages[mCurrent].refresh();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCurrent();
    }

    @Override
    public void onBackPressed() {
        if (mCurrent != 0) {
            selectTab(0);
            return;
        }
        super.onBackPressed();
    }

    public void pickApk() {
        if (mImporting) {
            Toast.makeText(this, R.string.import_running, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
            "application/vnd.android.package-archive",
            "application/octet-stream"
        });
        try {
            startActivityForResult(intent, REQUEST_IMPORT);
        } catch (Throwable t) {
            Toast.makeText(this, getString(R.string.import_failed, t.toString()),
                Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        importApk(uri, false);
    }

    private void importApk(final Uri uri, final boolean overwrite) {
        if (mImporting) {
            return;
        }
        mImporting = true;
        Toast.makeText(this, R.string.import_running, Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ContainerManager.ImportResult result =
                    ContainerManager.get(MainActivity.this).importApk(uri, overwrite);
                mHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        mImporting = false;
                        if (isFinishing()) {
                            return;
                        }
                        if (result.status == ContainerManager.IMPORT_EXISTS) {
                            confirmOverwrite(uri, result);
                        } else if (result.status == ContainerManager.IMPORT_OK) {
                            Toast.makeText(MainActivity.this,
                                getString(R.string.import_ok,
                                    result.app == null ? "" : result.app.displayName()),
                                Toast.LENGTH_SHORT).show();
                            selectTab(0);
                            mAppsPage.refresh();
                        } else {
                            showError(result.message);
                        }
                    }
                });
            }
        }, "container-import").start();
    }

    private void confirmOverwrite(final Uri uri, ContainerManager.ImportResult result) {
        String packageName = result.message == null ? "" : result.message;
        new AlertDialog.Builder(this)
            .setTitle(R.string.import_exists_title)
            .setMessage(getString(R.string.import_exists_message, packageName))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.overwrite, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    importApk(uri, true);
                }
            })
            .show();
    }

    private void showError(String message) {
        new AlertDialog.Builder(this)
            .setTitle(R.string.import_failed)
            .setMessage(message == null ? "" : message)
            .setPositiveButton(android.R.string.ok, null)
            .show();
    }

    public void launch(ContainerApp app) {
        if (app == null) {
            return;
        }
        try {
            ContainerManager.get(this).launch(this, app);
        } catch (Throwable t) {
            Toast.makeText(this, getString(R.string.launch_failed, t.toString()),
                Toast.LENGTH_LONG).show();
        }
    }

    public void confirmDelete(final ContainerApp app) {
        if (app == null) {
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(R.string.delete_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ContainerManager.get(MainActivity.this).delete(app.packageName);
                    if (mAppsPage != null) {
                        mAppsPage.refresh();
                    }
                }
            })
            .show();
    }

    public void openAppRecords(String packageName, String label) {
        mRecordsPage.setPackageFilter(packageName, label);
        selectTab(1);
    }

    public Context uiContext() {
        return mUiContext == null ? this : mUiContext;
    }

    public GuardStore store() {
        return GuardStore.get(this);
    }

    public static void setPendingTab(int index) {
        sPendingTab = index;
    }
}
