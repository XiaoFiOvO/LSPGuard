package com.xiaofiovo.lspguard.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.AppSummary;

import java.util.ArrayList;
import java.util.List;

public final class AppsAdapter extends BaseAdapter {

    private final MainActivity mActivity;
    private final LayoutInflater mInflater;
    private final List<Object> mData = new ArrayList<Object>();

    public AppsAdapter(MainActivity activity) {
        mActivity = activity;
        mInflater = LayoutInflater.from(activity.uiContext());
    }

    public void setData(List<Object> data) {
        mData.clear();
        if (data != null) {
            mData.addAll(data);
        }
    }

    @Override
    public int getCount() {
        return mData.size();
    }

    @Override
    public Object getItem(int position) {
        return mData.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return mData.get(position) instanceof String ? 0 : 1;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Object item = mData.get(position);
        if (item instanceof String) {
            View view = convertView;
            if (view == null || view.findViewById(R.id.app_header_letter) == null) {
                view = mInflater.inflate(R.layout.item_app_header, parent, false);
            }
            ((TextView) view.findViewById(R.id.app_header_letter)).setText((String) item);
            ((TextView) view.findViewById(R.id.app_header_letter))
                .setTextColor(ThemeManager.primary());
            return view;
        }

        View view = convertView;
        if (view == null || view.findViewById(R.id.app_name) == null) {
            view = mInflater.inflate(R.layout.item_app, parent, false);
        }
        bind(view, (AppSummary) item);
        return view;
    }

    private void bind(View view, final AppSummary app) {
        ImageView icon = view.findViewById(R.id.app_icon);
        TextView name = view.findViewById(R.id.app_name);
        TextView packageName = view.findViewById(R.id.app_package);
        TextView summary = view.findViewById(R.id.app_summary);
        TextView count = view.findViewById(R.id.app_count);

        icon.setImageDrawable(Ui.appIcon(mActivity, app.packageName));
        name.setText(app.displayName);
        packageName.setText(app.packageName);
        summary.setText(summaryOf(app));
        count.setText(mActivity.getString(R.string.apps_total, app.total));
        count.setTextColor(ThemeManager.primary());

        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View clicked) {
                mActivity.openAppRecords(app.packageName, app.displayName);
            }
        });
    }

    private String summaryOf(AppSummary app) {
        StringBuilder builder = new StringBuilder();
        append(builder, mActivity.getString(R.string.apps_summary_crash, app.crashCount), app.crashCount);
        append(builder, mActivity.getString(R.string.apps_summary_startup, app.startupCount), app.startupCount);
        append(builder, mActivity.getString(R.string.apps_summary_thread, app.threadCount), app.threadCount);
        append(builder, mActivity.getString(R.string.apps_summary_native, app.nativeCount), app.nativeCount);
        append(builder, mActivity.getString(R.string.apps_summary_exit, app.exitCount), app.exitCount);
        append(builder, mActivity.getString(R.string.apps_summary_ui, app.uiExitCount), app.uiExitCount);
        append(builder, mActivity.getString(R.string.apps_summary_looper, app.looperCount), app.looperCount);
        append(builder, mActivity.getString(R.string.apps_summary_other, app.otherCount), app.otherCount);
        return builder.toString();
    }

    private static void append(StringBuilder builder, String text, int count) {
        if (count <= 0) {
            return;
        }
        if (builder.length() > 0) {
            builder.append(" · ");
        }
        builder.append(text);
    }
}
