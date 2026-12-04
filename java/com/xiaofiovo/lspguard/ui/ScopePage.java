package com.xiaofiovo.lspguard.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.core.ScopeInfo;
import com.xiaofiovo.lspguard.data.GuardStore;

import java.util.ArrayList;
import java.util.List;

public final class ScopePage implements Page {

    private final MainActivity mActivity;
    private final View mRoot;
    private final ListView mList;
    private final TextView mEmpty;
    private final EditText mSearch;
    private final ScopeAdapter mAdapter;
    private List<ScopeInfo> mAll = new ArrayList<ScopeInfo>();

    public ScopePage(final MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity.uiContext()).inflate(R.layout.page_scope, null, false);
        mList = mRoot.findViewById(R.id.list_scopes);
        mEmpty = mRoot.findViewById(R.id.empty_scopes);
        mSearch = mRoot.findViewById(R.id.search_scope);

        ImageView info = mRoot.findViewById(R.id.scope_info_icon);
        info.setImageTintList(android.content.res.ColorStateList.valueOf(
            ThemeManager.primary()));
        ThemeManager.applyTonalButton((TextView) mRoot.findViewById(R.id.btn_open_lsposed));

        mAdapter = new ScopeAdapter(activity.uiContext());
        mList.setAdapter(mAdapter);
        mList.setEmptyView(mEmpty);

        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });

        mRoot.findViewById(R.id.btn_open_lsposed).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                mActivity.openLsposed();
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
        mAll = store.getScopes();
        applyFilter();
    }

    private void applyFilter() {
        String query = mSearch.getText().toString().trim().toLowerCase();
        List<ScopeInfo> filtered = new ArrayList<ScopeInfo>();
        for (ScopeInfo scope : mAll) {
            String name = Ui.appName(mActivity, scope.packageName);
            if (query.length() == 0
                || name.toLowerCase().contains(query)
                || scope.packageName.toLowerCase().contains(query)) {
                filtered.add(scope);
            }
        }
        mAdapter.setData(filtered);
        mAdapter.notifyDataSetChanged();
        mEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
