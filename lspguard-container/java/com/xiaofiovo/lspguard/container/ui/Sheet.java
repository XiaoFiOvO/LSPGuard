package com.xiaofiovo.lspguard.container.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import com.xiaofiovo.lspguard.container.R;
import com.xiaofiovo.lspguard.container.core.CrashRecord;

public final class Sheet {

    private Sheet() {
    }

    public static void showRecord(Context context, CrashRecord record) {
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.sheet_record_detail);
        applySheetInsets(dialog);

        ImageView icon = dialog.findViewById(R.id.detail_icon);
        TextView name = dialog.findViewById(R.id.detail_name);
        TextView badge = dialog.findViewById(R.id.detail_badge);
        TextView message = dialog.findViewById(R.id.detail_message);
        TextView packageName = dialog.findViewById(R.id.detail_package);
        TextView process = dialog.findViewById(R.id.detail_process);
        TextView thread = dialog.findViewById(R.id.detail_thread);
        TextView type = dialog.findViewById(R.id.detail_type);
        TextView time = dialog.findViewById(R.id.detail_time);
        final TextView stack = dialog.findViewById(R.id.detail_stack);

        icon.setImageDrawable(Ui.appIcon(context, record.packageName));
        name.setText(Ui.appName(context, record.packageName));
        badge.setText(Ui.typeLabel(context, record.type));
        badge.setBackgroundResource(Ui.typeBackground(record.type));
        badge.setTextColor(context.getColor(Ui.typeTextColor(record.type)));
        message.setText(record.message);
        packageName.setText(record.packageName);
        process.setText(record.processName);
        thread.setText(record.threadName);
        type.setText(Ui.typeLabel(context, record.type));
        time.setText(Ui.time(record.time));
        stack.setText(record.stack == null || record.stack.length() == 0
            ? record.message : record.stack);

        dialog.findViewById(R.id.btn_copy).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Ui.copy(context, "LSP Guard", stack.getText().toString());
            }
        });
        ThemeManager.applyPrimaryButton(
            (TextView) dialog.findViewById(R.id.btn_copy));
        dialog.findViewById(R.id.btn_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dialog.dismiss();
            }
        });

        dialog.show();
        configure(dialog, 0.64f);
        dialog.setCanceledOnTouchOutside(true);
    }

    private static void configure(Dialog dialog, float heightRatio) {
        Window window = dialog.getWindow();
        if (window == null) {
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        int height = (int) (dialog.getContext().getResources()
            .getDisplayMetrics().heightPixels * heightRatio);
        int width = Math.min(dialog.getContext().getResources()
            .getDisplayMetrics().widthPixels, Ui.dp(dialog.getContext(), 640));
        window.setLayout(width, height);
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.42f);
        window.setWindowAnimations(R.style.SheetAnimation);
    }

    private static void applySheetInsets(Dialog dialog) {
        final View root = dialog.findViewById(R.id.sheet_root);
        if (root == null) {
            return;
        }
        final int baseBottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                int bottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
                } else {
                    bottom = insets.getSystemWindowInsetBottom();
                }
                view.setPadding(view.getPaddingLeft(), view.getPaddingTop(),
                    view.getPaddingRight(), baseBottom + bottom);
                return insets;
            }
        });
        root.requestApplyInsets();
    }
}
