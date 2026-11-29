package com.xiaofiovo.lspguard.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.ScopeInfo;
import com.xiaofiovo.lspguard.data.GuardStore;

import java.util.ArrayList;
import java.util.List;

public final class ScopeAdapter extends BaseAdapter {

    private final Context mContext;
    private final LayoutInflater mInflater;
    private final GuardStore mStore;
    private final List<ScopeInfo> mData = new ArrayList<ScopeInfo>();

    public ScopeAdapter(Context context) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
        mStore = GuardStore.get(context);
    }

    public void setData(List<ScopeInfo> data) {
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
    public ScopeInfo getItem(int position) {
        return mData.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = mInflater.inflate(R.layout.item_scope, parent, false);
        }
        final ScopeInfo scope = mData.get(position);
        ImageView icon = view.findViewById(R.id.scope_icon);
        TextView name = view.findViewById(R.id.scope_name);
        TextView packageName = view.findViewById(R.id.scope_package);
        TextView lastSeen = view.findViewById(R.id.scope_last_seen);
        TextView count = view.findViewById(R.id.scope_count);
        Switch toggle = view.findViewById(R.id.scope_switch);

        icon.setImageDrawable(Ui.appIcon(mContext, scope.packageName));
        name.setText(Ui.appName(mContext, scope.packageName));
        packageName.setText(scope.packageName);
        lastSeen.setText(mContext.getString(R.string.scope_last_seen, Ui.time(scope.lastSeen)));
        count.setText(mContext.getString(R.string.scope_count, scope.count));

        toggle.setOnCheckedChangeListener(null);
        toggle.setChecked(!mStore.isDisabled(scope.packageName));
        ThemeManager.applySwitch(toggle);
        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                mStore.setDisabled(scope.packageName, !checked);
                Ui.toast(mContext, R.string.saved_restart);
            }
        });
        return view;
    }
}
