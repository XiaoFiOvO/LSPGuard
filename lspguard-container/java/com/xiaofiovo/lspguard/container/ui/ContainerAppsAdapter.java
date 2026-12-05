package com.xiaofiovo.lspguard.container.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.container.ContainerApp;
import com.xiaofiovo.lspguard.container.data.GuardStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ContainerAppsAdapter extends BaseAdapter {

    public interface Listener {
        void onLaunch(ContainerApp app);

        void onDelete(ContainerApp app);
    }

    private final Context mContext;
    private final LayoutInflater mInflater;
    private final Listener mListener;
    private final List<ContainerApp> mData = new ArrayList<ContainerApp>();
    private final Map<String, Bitmap> mIcons = new HashMap<String, Bitmap>();

    public ContainerAppsAdapter(Context context, Listener listener) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
        mListener = listener;
    }

    public void setData(List<ContainerApp> data) {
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
    public ContainerApp getItem(int position) {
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
            view = mInflater.inflate(R.layout.item_container, parent, false);
        }
        bind(view, getItem(position));
        return view;
    }

    private void bind(View view, final ContainerApp app) {
        ImageView icon = view.findViewById(R.id.container_icon);
        TextView name = view.findViewById(R.id.container_name);
        TextView packageName = view.findViewById(R.id.container_package);
        TextView summary = view.findViewById(R.id.container_summary);
        TextView launch = view.findViewById(R.id.container_launch);
        ImageView delete = view.findViewById(R.id.container_delete);

        icon.setImageDrawable(iconOf(app));
        name.setText(app.displayName());
        packageName.setText(app.packageName);

        StringBuilder text = new StringBuilder();
        String version = app.versionName == null || app.versionName.length() == 0
            ? "" : "v" + app.versionName;
        text.append(mContext.getString(R.string.container_summary, version,
            app.activityCount, app.permissionCount));
        if (app.hasNativeLibs) {
            text.append(" · ").append(mContext.getString(R.string.container_native));
        }
        int crashes = GuardStore.get(mContext).getCrashCount(app.packageName);
        if (crashes > 0) {
            text.append(" · ").append(mContext.getString(R.string.apps_summary_crash, crashes));
        }
        summary.setText(text.toString());

        ThemeManager.applyChip(launch, true);
        delete.setImageTintList(ColorStateList.valueOf(ThemeManager.error()));

        View.OnClickListener launchClick = new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mListener.onLaunch(app);
            }
        };
        view.setOnClickListener(launchClick);
        launch.setOnClickListener(launchClick);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mListener.onDelete(app);
            }
        });
        view.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                mListener.onDelete(app);
                return true;
            }
        });
    }

    private Drawable iconOf(ContainerApp app) {
        if (app.iconPath != null) {
            Bitmap cached = mIcons.get(app.iconPath);
            if (cached == null) {
                try {
                    cached = BitmapFactory.decodeFile(app.iconPath);
                } catch (Throwable ignored) {
                }
                if (cached != null) {
                    mIcons.put(app.iconPath, cached);
                }
            }
            if (cached != null) {
                return new BitmapDrawable(mContext.getResources(), cached);
            }
        }
        return mContext.getDrawable(R.drawable.ic_app_placeholder);
    }
}
