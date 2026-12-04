package com.xiaofiovo.lspguard.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.UpdateChecker;
import com.xiaofiovo.lspguard.data.GuardStore;

public final class SettingsPage implements Page {

    private static final String WEBSITE = "https://lspguard.xiaofiovo.com";
    private static final String REPOSITORY = "https://github.com/XiaoFiOvO/LSPGuard";

    private final MainActivity mActivity;
    private final View mRoot;
    private final TextView mValueLanguage;
    private final TextView mValueColor;
    private final View mValueColorDot;
    private final TextView mValueVersion;
    private final TextView mValueUpdate;

    public SettingsPage(final MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity.uiContext()).inflate(R.layout.page_settings, null, false);

        mValueLanguage = mRoot.findViewById(R.id.value_language);
        mValueColor = mRoot.findViewById(R.id.value_color);
        mValueColorDot = mRoot.findViewById(R.id.value_color_dot);
        mValueVersion = mRoot.findViewById(R.id.value_version);
        mValueUpdate = mRoot.findViewById(R.id.value_update);

        mRoot.findViewById(R.id.row_experimental).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Dialogs.showExperimental(activity);
            }
        });
        mRoot.findViewById(R.id.row_language).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Dialogs.showLanguage(activity);
            }
        });
        mRoot.findViewById(R.id.row_color).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Dialogs.showColor(activity);
            }
        });
        mRoot.findViewById(R.id.row_update).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                activity.checkForUpdates(true);
            }
        });
        mRoot.findViewById(R.id.row_website).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                open(activity, WEBSITE);
            }
        });
        mRoot.findViewById(R.id.row_repository).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                open(activity, REPOSITORY);
            }
        });

        ThemeManager.applyPrimaryIcon(mRoot.findViewById(R.id.experimental_icon));
        ThemeManager.applyPrimaryText((TextView) mRoot.findViewById(R.id.label_protection));
        ThemeManager.applyPrimaryText((TextView) mRoot.findViewById(R.id.label_experimental));
        ThemeManager.applyPrimaryText((TextView) mRoot.findViewById(R.id.label_appearance));
        ThemeManager.applyPrimaryText((TextView) mRoot.findViewById(R.id.label_about));
        refresh();
    }

    @Override
    public View getView() {
        return mRoot;
    }

    @Override
    public void refresh() {
        GuardStore store = mActivity.store();
        setChecked(R.id.setting_enabled, store.isEnabled());
        setChecked(R.id.setting_all, store.isInterceptAll());
        setChecked(R.id.setting_exit, store.isInterceptExit());
        setChecked(R.id.setting_ui_exit, store.isInterceptUiExit());
        setChecked(R.id.setting_looper_quit, store.isInterceptLooperQuit());
        setChecked(R.id.setting_notify, store.isNotifyEnabled());

        mValueLanguage.setText(AppLanguage.label(mActivity, AppLanguage.current(mActivity)));
        mValueColor.setText(ThemeManager.colorLabel(mActivity));
        mValueColorDot.setBackground(ThemeManager.swatch(ThemeManager.colorSeed(), false));

        String version = currentVersion();
        mValueVersion.setText(version);
        mValueUpdate.setText(mActivity.getString(R.string.about_update_desc, version));
    }

    private void setChecked(int id, boolean checked) {
        Switch view = mRoot.findViewById(id);
        ThemeManager.applySwitch(view);
        view.setOnCheckedChangeListener(null);
        view.setChecked(checked);
        view.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean value) {
                if (button.getId() == R.id.setting_enabled) {
                    mActivity.store().setEnabled(value);
                } else if (button.getId() == R.id.setting_all) {
                    mActivity.store().setInterceptAll(value);
                } else if (button.getId() == R.id.setting_exit) {
                    mActivity.store().setInterceptExit(value);
                } else if (button.getId() == R.id.setting_ui_exit) {
                    mActivity.store().setInterceptUiExit(value);
                } else if (button.getId() == R.id.setting_looper_quit) {
                    mActivity.store().setInterceptLooperQuit(value);
                } else {
                    mActivity.store().setNotifyEnabled(value);
                }
                Ui.toast(mActivity, R.string.saved_restart);
            }
        });
    }

    private String currentVersion() {
        try {
            return mActivity.getPackageManager()
                .getPackageInfo(mActivity.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return UpdateChecker.FALLBACK_VERSION;
        }
    }

    private static void open(Context context, String url) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Ui.toast(context, R.string.open_link_failed);
        }
    }
}
