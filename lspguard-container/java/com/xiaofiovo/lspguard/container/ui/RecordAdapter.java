package com.xiaofiovo.lspguard.container.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.core.CrashRecord;

import java.util.ArrayList;
import java.util.List;

public final class RecordAdapter extends BaseAdapter {

    private final Context mContext;
    private final LayoutInflater mInflater;
    private final List<CrashRecord> mData = new ArrayList<CrashRecord>();

    public RecordAdapter(Context context) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
    }

    public void setData(List<CrashRecord> data) {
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
    public CrashRecord getItem(int position) {
        return mData.get(position);
    }

    @Override
    public long getItemId(int position) {
        return mData.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = mInflater.inflate(R.layout.item_record, parent, false);
        }
        bind(view, mData.get(position), mContext);
        return view;
    }

    public static void bind(View view, final CrashRecord record, final Context context) {
        ImageView icon = view.findViewById(R.id.record_icon);
        TextView name = view.findViewById(R.id.record_name);
        TextView badge = view.findViewById(R.id.record_badge);
        TextView message = view.findViewById(R.id.record_message);
        TextView time = view.findViewById(R.id.record_time);
        TextView process = view.findViewById(R.id.record_process);

        icon.setImageDrawable(Ui.appIcon(context, record.packageName));
        name.setText(Ui.appName(context, record.packageName));
        badge.setText(Ui.typeLabel(context, record.type));
        badge.setBackgroundResource(Ui.typeBackground(record.type));
        badge.setTextColor(context.getColor(Ui.typeTextColor(record.type)));
        message.setText(Ui.shortText(record.message, 180));
        time.setText(Ui.time(record.time));
        String target = record.packageName == null ? "" : record.packageName;
        if (record.processName != null && record.processName.length() > 0
            && !record.processName.equals(record.packageName)) {
            target = target + " · " + record.processName;
        }
        process.setText(target);

        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View clicked) {
                Sheet.showRecord(context, record);
            }
        });
    }
}
