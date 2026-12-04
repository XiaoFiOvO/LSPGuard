package com.xiaofiovo.lspguard.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.CrashRecord;
import com.xiaofiovo.lspguard.data.GuardStore;

import java.util.List;

public final class HomePage implements Page {

    private final MainActivity mActivity;
    private final View mRoot;
    private final Switch mMaster;
    private final TextView mStatusTitle;
    private final TextView mStatusSubtitle;
    private final TextView mStatApps;
    private final TextView mStatTotal;
    private final TextView mStatToday;
    private final LinearLayout mLatest;
    private final TextView mLatestEmpty;
    private final TextView mSilent;

    public HomePage(MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity.uiContext()).inflate(R.layout.page_home, null, false);
        mMaster = mRoot.findViewById(R.id.switch_master);
        mStatusTitle = mRoot.findViewById(R.id.status_title);
        mStatusSubtitle = mRoot.findViewById(R.id.status_subtitle);
        mStatApps = mRoot.findViewById(R.id.stat_apps);
        mStatTotal = mRoot.findViewById(R.id.stat_total);
        mStatToday = mRoot.findViewById(R.id.stat_today);
        mLatest = mRoot.findViewById(R.id.latest_container);
        mLatestEmpty = mRoot.findViewById(R.id.latest_empty);
        mSilent = mRoot.findViewById(R.id.btn_silent);

        View shieldBg = mRoot.findViewById(R.id.shield_bg);
        ImageView shieldIcon = mRoot.findViewById(R.id.shield_icon);
        shieldBg.setBackground(ThemeManager.circle(ThemeManager.primaryContainer()));
        shieldIcon.setImageTintList(ColorStateList.valueOf(ThemeManager.primary()));
        ((TextView) mRoot.findViewById(R.id.btn_view_all))
            .setTextColor(ThemeManager.primary());
        ThemeManager.applySwitch(mMaster);

        mRoot.findViewById(R.id.btn_view_all).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mActivity.selectTab(1);
            }
        });

        mSilent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                GuardStore store = mActivity.store();
                boolean silent = store.isEnabled() && !store.isNotifyEnabled();
                if (silent) {
                    store.setNotifyEnabled(true);
                    Ui.toast(mActivity, R.string.silent_guard_disabled);
                } else {
                    store.setEnabled(true);
                    store.setNotifyEnabled(false);
                    Ui.toast(mActivity, R.string.silent_guard_enabled);
                }
                refresh();
            }
        });

        mMaster.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                mActivity.store().setEnabled(checked);
                Ui.toast(mActivity, R.string.saved_restart);
                refresh();
            }
        });
    }

    @Override
    public View getView() {
        return mRoot;
    }

    @Override
    public void refresh() {
        GuardStore store = mActivity.store();
        GuardStore.Stats stats = store.getStats();
        boolean enabled = store.isEnabled();

        mMaster.setOnCheckedChangeListener(null);
        mMaster.setChecked(enabled);
        mMaster.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                mActivity.store().setEnabled(checked);
                Ui.toast(mActivity, R.string.saved_restart);
                refresh();
            }
        });

        mStatusTitle.setText(enabled ? R.string.protection_on : R.string.protection_off);
        mStatusSubtitle.setText(mActivity.getString(R.string.intercepted_count, stats.total));
        mStatApps.setText(String.valueOf(stats.apps));
        mStatTotal.setText(String.valueOf(stats.total));
        mStatToday.setText(String.valueOf(stats.today));
        updateSilentButton(enabled && !store.isNotifyEnabled());

        mLatest.removeAllViews();
        List<CrashRecord> records = store.getRecords(3, "all");
        if (records.isEmpty()) {
            mLatestEmpty.setVisibility(View.VISIBLE);
        } else {
            mLatestEmpty.setVisibility(View.GONE);
            LayoutInflater inflater = LayoutInflater.from(mActivity.uiContext());
            for (CrashRecord record : records) {
                View row = inflater.inflate(R.layout.item_record, mLatest, false);
                RecordAdapter.bind(row, record, mActivity);
                mLatest.addView(row);
            }
        }
    }

    private void tintSilentIcon(int color) {
        Drawable[] drawables = mSilent.getCompoundDrawablesRelative();
        for (Drawable drawable : drawables) {
            if (drawable != null) {
                drawable.mutate();
                drawable.setTint(color);
            }
        }
    }

    private void updateSilentButton(boolean silent) {
        mSilent.setText(silent ? R.string.silent_guard_on : R.string.silent_guard);
        if (silent) {
            ThemeManager.applyPrimaryButton(mSilent);
            tintSilentIcon(ThemeManager.onPrimary());
        } else {
            ThemeManager.applyTonalButton(mSilent);
            tintSilentIcon(ThemeManager.primary());
        }
    }
}
