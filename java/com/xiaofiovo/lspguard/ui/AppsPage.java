package com.xiaofiovo.lspguard.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.AppSummary;
import com.xiaofiovo.lspguard.data.GuardStore;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class AppsPage implements Page {

    private final MainActivity mActivity;
    private final View mRoot;
    private final ListView mList;
    private final TextView mEmpty;
    private final AppsAdapter mAdapter;

    public AppsPage(MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity.uiContext()).inflate(R.layout.page_apps, null, false);
        mList = mRoot.findViewById(R.id.list_apps);
        mEmpty = mRoot.findViewById(R.id.empty_apps);
        mAdapter = new AppsAdapter(activity);
        mList.setAdapter(mAdapter);
        mList.setEmptyView(mEmpty);
    }

    @Override
    public View getView() {
        return mRoot;
    }

    @Override
    public void refresh() {
        GuardStore store = mActivity.store();
        List<AppSummary> apps = store.getInterceptedApps();
        for (AppSummary app : apps) {
            app.displayName = Ui.appName(mActivity, app.packageName);
        }
        Collections.sort(apps, new Comparator<AppSummary>() {
            private final Collator collator = Collator.getInstance(Locale.ENGLISH);

            @Override
            public int compare(AppSummary left, AppSummary right) {
                boolean leftLatin = startsWithLatin(left.displayName);
                boolean rightLatin = startsWithLatin(right.displayName);
                if (leftLatin != rightLatin) {
                    return leftLatin ? -1 : 1;
                }
                int result = collator.compare(left.displayName, right.displayName);
                if (result != 0) {
                    return result;
                }
                return left.packageName.compareToIgnoreCase(right.packageName);
            }
        });

        List<Object> items = new ArrayList<Object>();
        String lastHeader = null;
        for (AppSummary app : apps) {
            String header = headerOf(app.displayName);
            if (!header.equals(lastHeader)) {
                items.add(header);
                lastHeader = header;
            }
            items.add(app);
        }
        mAdapter.setData(items);
        mAdapter.notifyDataSetChanged();
    }

    private static boolean startsWithLatin(String name) {
        if (name == null || name.length() == 0) {
            return false;
        }
        char first = name.charAt(0);
        return (first >= 'A' && first <= 'Z') || (first >= 'a' && first <= 'z');
    }

    private static String headerOf(String name) {
        if (name == null || name.length() == 0) {
            return "#";
        }
        char first = name.charAt(0);
        if (first >= 'a' && first <= 'z') {
            first = (char) (first - 'a' + 'A');
        }
        if (first >= 'A' && first <= 'Z') {
            return String.valueOf(first);
        }
        return "#";
    }
}
