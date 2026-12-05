package com.xiaofiovo.lspguard.container.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.container.ContainerApp;
import com.xiaofiovo.lspguard.container.container.ContainerManager;

import java.util.List;

public final class ContainerAppsPage implements Page {

    private final MainActivity mActivity;
    private final View mRoot;
    private final ListView mList;
    private final TextView mStats;
    private final ContainerAppsAdapter mAdapter;

    public ContainerAppsPage(final MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity.uiContext())
            .inflate(R.layout.page_containers, null, false);
        mList = mRoot.findViewById(R.id.list_containers);
        mStats = mRoot.findViewById(R.id.container_stats);
        mAdapter = new ContainerAppsAdapter(activity, new ContainerAppsAdapter.Listener() {
            @Override
            public void onLaunch(ContainerApp app) {
                mActivity.launch(app);
            }

            @Override
            public void onDelete(ContainerApp app) {
                mActivity.confirmDelete(app);
            }
        });
        mList.setAdapter(mAdapter);
        View empty = mRoot.findViewById(R.id.empty_containers);
        mList.setEmptyView(empty);

        View importButton = mRoot.findViewById(R.id.btn_import);
        importButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mActivity.pickApk();
            }
        });
        View importEmpty = mRoot.findViewById(R.id.btn_import_empty);
        importEmpty.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mActivity.pickApk();
            }
        });
    }

    @Override
    public View getView() {
        return mRoot;
    }

    @Override
    public void refresh() {
        List<ContainerApp> apps = ContainerManager.get(mActivity).list();
        mAdapter.setData(apps);
        mAdapter.notifyDataSetChanged();
        int crashes = 0;
        for (ContainerApp app : apps) {
            crashes += mActivity.store().getCrashCount(app.packageName);
        }
        mStats.setText(mActivity.getString(R.string.container_stats, apps.size(), crashes));
    }
}
