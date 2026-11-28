package io.github.xiaofiovo.lspguard.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import io.github.xiaofiovo.lspguard.R;
import io.github.xiaofiovo.lspguard.data.GuardStore;

public final class RecordsPage implements Page {

    private final MainActivity mActivity;
    private final View mRoot;
    private final ListView mList;
    private final TextView mEmpty;
    private final RecordAdapter mAdapter;
    private final TextView mChipAll;
    private final TextView mChipCrash;
    private final TextView mChipExit;
    private final TextView mChipOther;
    private String mFilter = "all";

    public RecordsPage(final MainActivity activity) {
        mActivity = activity;
        mRoot = LayoutInflater.from(activity).inflate(R.layout.page_records, null, false);
        mList = mRoot.findViewById(R.id.list_records);
        mEmpty = mRoot.findViewById(R.id.empty_records);
        mChipAll = mRoot.findViewById(R.id.chip_all);
        mChipCrash = mRoot.findViewById(R.id.chip_crash);
        mChipExit = mRoot.findViewById(R.id.chip_exit);
        mChipOther = mRoot.findViewById(R.id.chip_other);

        mAdapter = new RecordAdapter(activity);
        mList.setAdapter(mAdapter);
        mList.setEmptyView(mEmpty);

        mChipAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setFilter("all");
            }
        });
        mChipCrash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setFilter("crash");
            }
        });
        mChipExit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setFilter("exit");
            }
        });
        mChipOther.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setFilter("other");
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

    private void setFilter(String filter) {
        mFilter = filter;
        mChipAll.setSelected("all".equals(filter));
        mChipCrash.setSelected("crash".equals(filter));
        mChipExit.setSelected("exit".equals(filter));
        mChipOther.setSelected("other".equals(filter));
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
        mAdapter.setData(store.getRecords(200, mFilter));
        mAdapter.notifyDataSetChanged();
    }
}
