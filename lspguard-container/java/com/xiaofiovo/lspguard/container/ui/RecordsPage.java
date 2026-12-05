package com.xiaofiovo.lspguard.container.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.data.GuardStore;

public final class RecordsPage implements Page {

    private final MainActivity mActivity;
    private final View mRoot;
    private final ListView mList;
    private final TextView mEmpty;
    private final RecordAdapter mAdapter;
    private final TextView mChipAll;
    private final TextView mChipCrash;
    private final TextView mChipStartup;
    private final TextView mChipThread;
    private final TextView mChipNative;
    private final TextView mChipExit;
    private final TextView mChipUi;
    private final TextView mChipLooper;
    private final TextView mChipOther;
    private final View mAppFilter;
    private final ImageView mAppFilterIcon;
    private final TextView mAppFilterName;
    private String mFilter = "all";
    private String mPackageFilter;
    private String mPackageLabel;

    public RecordsPage(final MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity.uiContext()).inflate(R.layout.page_records, null, false);
        mList = mRoot.findViewById(R.id.list_records);
        mEmpty = mRoot.findViewById(R.id.empty_records);
        mChipAll = mRoot.findViewById(R.id.chip_all);
        mChipCrash = mRoot.findViewById(R.id.chip_crash);
        mChipStartup = mRoot.findViewById(R.id.chip_startup);
        mChipThread = mRoot.findViewById(R.id.chip_thread);
        mChipNative = mRoot.findViewById(R.id.chip_native);
        mChipExit = mRoot.findViewById(R.id.chip_exit);
        mChipUi = mRoot.findViewById(R.id.chip_ui);
        mChipLooper = mRoot.findViewById(R.id.chip_looper);
        mChipOther = mRoot.findViewById(R.id.chip_other);
        mAppFilter = mRoot.findViewById(R.id.record_app_filter);
        mAppFilterIcon = mRoot.findViewById(R.id.record_app_filter_icon);
        mAppFilterName = mRoot.findViewById(R.id.record_app_filter_name);
        ((TextView) mRoot.findViewById(R.id.record_app_filter_clear))
            .setTextColor(ThemeManager.primary());
        ((TextView) mRoot.findViewById(R.id.btn_clear))
            .setTextColor(ThemeManager.error());

        mAdapter = new RecordAdapter(activity.uiContext());
        mList.setAdapter(mAdapter);
        mList.setEmptyView(mEmpty);

        bindChip(mChipAll, "all");
        bindChip(mChipCrash, "crash");
        bindChip(mChipStartup, "startup");
        bindChip(mChipThread, "thread");
        bindChip(mChipNative, "native");
        bindChip(mChipExit, "exit");
        bindChip(mChipUi, "ui");
        bindChip(mChipLooper, "looper");
        bindChip(mChipOther, "other");

        mRoot.findViewById(R.id.record_app_filter_clear).setOnClickListener(
            new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    clearPackageFilter();
                }
            });

        mRoot.findViewById(R.id.btn_clear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                confirmClear();
            }
        });

        setFilter("all");
    }

    private void bindChip(TextView chip, final String filter) {
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setFilter(filter);
            }
        });
    }

    public void setPackageFilter(String packageName, String label) {
        mPackageFilter = packageName;
        mPackageLabel = label;
        updateAppFilter();
        refresh();
    }

    public void clearPackageFilter() {
        mPackageFilter = null;
        mPackageLabel = null;
        updateAppFilter();
        refresh();
    }

    private void updateAppFilter() {
        boolean visible = mPackageFilter != null && mPackageFilter.length() > 0;
        mAppFilter.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) {
            return;
        }
        mAppFilterIcon.setImageDrawable(Ui.appIcon(mActivity, mPackageFilter));
        mAppFilterName.setText(mPackageLabel == null || mPackageLabel.length() == 0
            ? mPackageFilter : mPackageLabel);
    }

    private void setFilter(String filter) {
        mFilter = filter;
        mChipAll.setSelected("all".equals(filter));
        mChipCrash.setSelected("crash".equals(filter));
        mChipStartup.setSelected("startup".equals(filter));
        mChipThread.setSelected("thread".equals(filter));
        mChipNative.setSelected("native".equals(filter));
        mChipExit.setSelected("exit".equals(filter));
        mChipUi.setSelected("ui".equals(filter));
        mChipLooper.setSelected("looper".equals(filter));
        mChipOther.setSelected("other".equals(filter));
        ThemeManager.applyChip(mChipAll, "all".equals(filter));
        ThemeManager.applyChip(mChipCrash, "crash".equals(filter));
        ThemeManager.applyChip(mChipStartup, "startup".equals(filter));
        ThemeManager.applyChip(mChipThread, "thread".equals(filter));
        ThemeManager.applyChip(mChipNative, "native".equals(filter));
        ThemeManager.applyChip(mChipExit, "exit".equals(filter));
        ThemeManager.applyChip(mChipUi, "ui".equals(filter));
        ThemeManager.applyChip(mChipLooper, "looper".equals(filter));
        ThemeManager.applyChip(mChipOther, "other".equals(filter));
        refresh();
    }

    private void confirmClear() {
        new AlertDialog.Builder(mActivity)
            .setTitle(R.string.clear_confirm_title)
            .setMessage(R.string.clear_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.confirm_clear, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    mActivity.store().clearRecords();
                    refresh();
                }
            })
            .show();
    }

    @Override
    public View getView() {
        return mRoot;
    }

    @Override
    public void refresh() {
        GuardStore store = mActivity.store();
        mAdapter.setData(store.getRecords(200, mFilter, mPackageFilter));
        mAdapter.notifyDataSetChanged();
    }
}
