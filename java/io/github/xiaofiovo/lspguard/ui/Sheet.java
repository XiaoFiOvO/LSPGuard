package io.github.xiaofiovo.lspguard.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import io.github.xiaofiovo.lspguard.R;
import io.github.xiaofiovo.lspguard.core.CrashRecord;
import io.github.xiaofiovo.lspguard.core.UpdateChecker;
import io.github.xiaofiovo.lspguard.data.GuardStore;

public final class Sheet {

    private interface Setter {
        void set(boolean value);
    }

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

    public static void showSettings(Context context) {
        final GuardStore store = GuardStore.get(context);
        final Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.sheet_settings);
        applySheetInsets(dialog);

        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_enabled), store.isEnabled(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setEnabled(value);
                }
            });
        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_all), store.isInterceptAll(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setInterceptAll(value);
                }
            });
        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_exit), store.isInterceptExit(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setInterceptExit(value);
                }
            });
        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_ui_exit), store.isInterceptUiExit(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setInterceptUiExit(value);
                }
            });
        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_looper_quit), store.isInterceptLooperQuit(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setInterceptLooperQuit(value);
                }
            });
        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_notify), store.isNotifyEnabled(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setNotifyEnabled(value);
                }
            });
        bindSwitch(context, (Switch) dialog.findViewById(R.id.setting_native), store.isNativeRecovery(),
            new Setter() {
                @Override
                public void set(boolean value) {
                    store.setNativeRecovery(value);
                }
            });

        TextView updateCurrent = dialog.findViewById(R.id.update_current);
        try {
            String version = context.getPackageManager()
                .getPackageInfo(context.getPackageName(), 0).versionName;
            updateCurrent.setText(context.getString(R.string.current_version, version));
        } catch (Throwable t) {
            updateCurrent.setText(context.getString(R.string.current_version,
                UpdateChecker.FALLBACK_VERSION));
        }
        dialog.findViewById(R.id.row_update).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (context instanceof MainActivity) {
                    ((MainActivity) context).checkForUpdates(true);
                }
            }
        });

        dialog.findViewById(R.id.btn_settings_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dialog.dismiss();
            }
        });

        dialog.show();
        configure(dialog, 0.62f);
        dialog.setCanceledOnTouchOutside(false);
    }

    private static void bindSwitch(final Context context, Switch view, boolean checked,
                                   final Setter setter) {
        view.setOnCheckedChangeListener(null);
        view.setChecked(checked);
        view.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean isChecked) {
                setter.set(isChecked);
                Ui.toast(context, R.string.saved_restart);
            }
        });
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
