package com.xiaofiovo.lspguard.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.xiaofiovo.lspguard.R;
import com.xiaofiovo.lspguard.data.GuardStore;

import java.util.Locale;

public final class Dialogs {

    private Dialogs() {
    }

    public static void showExperimental(final Activity activity) {
        final GuardStore store = GuardStore.get(activity);
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_experimental);

        ImageView warning = dialog.findViewById(R.id.experimental_warning_icon);
        warning.setImageTintList(ColorStateList.valueOf(activity.getColor(R.color.warning)));

        final Switch nativeSwitch = dialog.findViewById(R.id.experimental_native);
        nativeSwitch.setChecked(store.isNativeRecovery());
        ThemeManager.applySwitch(nativeSwitch);
        nativeSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                store.setNativeRecovery(checked);
                Ui.toast(activity, R.string.saved_restart);
            }
        });

        TextView done = dialog.findViewById(R.id.btn_experimental_done);
        ThemeManager.applyPrimaryButton(done);
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dialog.dismiss();
            }
        });

        show(activity, dialog, 360, 0f);
    }

    public static void showLanguage(final Activity activity) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_options);

        TextView desc = dialog.findViewById(R.id.options_desc);
        desc.setText(R.string.language_note);

        final RadioGroup group = dialog.findViewById(R.id.options_container);
        String current = AppLanguage.current(activity);
        String[] values = {AppLanguage.SYSTEM, AppLanguage.ZH_HANT,
            AppLanguage.ZH_CN, AppLanguage.EN};
        LayoutInflater inflater = LayoutInflater.from(activity);
        for (String value : values) {
            RadioButton option = (RadioButton) inflater.inflate(
                R.layout.item_option, group, false);
            option.setText(AppLanguage.label(activity, value));
            option.setChecked(value.equals(current));
            option.setButtonTintList(ColorStateList.valueOf(ThemeManager.primary()));
            final String selected = value;
            option.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (!selected.equals(AppLanguage.current(activity))) {
                        AppLanguage.set(activity, selected);
                        dialog.dismiss();
                        MainActivity.setPendingTab(4);
                        activity.recreate();
                    } else {
                        dialog.dismiss();
                    }
                }
            });
            group.addView(option);
        }

        TextView cancel = dialog.findViewById(R.id.btn_options_cancel);
        ThemeManager.applyTonalButton(cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dialog.dismiss();
            }
        });

        show(activity, dialog, 340, 0f);
    }

    public static void showColor(final Activity activity) {
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_color);

        final View preview = dialog.findViewById(R.id.color_preview);
        final TextView previewName = dialog.findViewById(R.id.color_preview_name);
        final TextView previewHex = dialog.findViewById(R.id.color_preview_hex);
        final View defaultSwatch = dialog.findViewById(R.id.default_swatch);
        final ImageView defaultCheck = dialog.findViewById(R.id.check_default);
        final LinearLayout presetRows = dialog.findViewById(R.id.preset_rows);
        final SeekBar hueBar = dialog.findViewById(R.id.hue_bar);
        final SeekBar satBar = dialog.findViewById(R.id.sat_bar);
        final View hueGradient = dialog.findViewById(R.id.hue_gradient);
        final View satGradient = dialog.findViewById(R.id.sat_gradient);

        setHueGradient(hueGradient);

        final String[] mode = {ThemeManager.colorMode()};
        final int[] seed = {ThemeManager.colorSeed()};

        defaultSwatch.setBackground(ThemeManager.swatch(ThemeManager.DEFAULT_COLOR, false));
        defaultCheck.setImageTintList(ColorStateList.valueOf(ThemeManager.primary()));

        applySeekBar(hueBar);
        applySeekBar(satBar);
        float[] hsv = new float[3];
        Color.colorToHSV(seed[0], hsv);
        hueBar.setProgress(Math.round(hsv[0]));
        satBar.setProgress(Math.round(hsv[1] * 100f));
        updateSaturationGradient(satGradient, hueBar.getProgress());

        updateColorPreview(preview, previewName, previewHex, defaultCheck, presetRows,
            mode[0], seed[0]);

        dialog.findViewById(R.id.row_color_default).setOnClickListener(
            new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    mode[0] = ThemeManager.MODE_DEFAULT;
                    seed[0] = ThemeManager.DEFAULT_COLOR;
                    float[] values = new float[3];
                    Color.colorToHSV(seed[0], values);
                    hueBar.setProgress(Math.round(values[0]));
                    satBar.setProgress(Math.round(values[1] * 100f));
                    updateSaturationGradient(satGradient, hueBar.getProgress());
                    updateColorPreview(preview, previewName, previewHex, defaultCheck,
                        presetRows, mode[0], seed[0]);
                }
            });

        buildPresets(activity, presetRows, new PresetListener() {
            @Override
            public void onPreset(int color) {
                mode[0] = ThemeManager.MODE_PRESET;
                seed[0] = color;
                float[] values = new float[3];
                Color.colorToHSV(color, values);
                hueBar.setProgress(Math.round(values[0]));
                satBar.setProgress(Math.round(values[1] * 100f));
                updateSaturationGradient(satGradient, hueBar.getProgress());
                updateColorPreview(preview, previewName, previewHex, defaultCheck,
                    presetRows, mode[0], seed[0]);
            }
        });

        SeekBar.OnSeekBarChangeListener custom = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                mode[0] = ThemeManager.MODE_CUSTOM;
                float hue = hueBar.getProgress() % 360;
                float saturation = Math.max(0.12f, satBar.getProgress() / 100f);
                seed[0] = Color.HSVToColor(new float[]{hue, saturation, 1f});
                updateSaturationGradient(satGradient, hueBar.getProgress());
                updateColorPreview(preview, previewName, previewHex, defaultCheck,
                    presetRows, mode[0], seed[0]);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
        hueBar.setOnSeekBarChangeListener(custom);
        satBar.setOnSeekBarChangeListener(custom);

        TextView cancel = dialog.findViewById(R.id.btn_color_cancel);
        ThemeManager.applyTonalButton(cancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                dialog.dismiss();
            }
        });

        TextView apply = dialog.findViewById(R.id.btn_color_apply);
        ThemeManager.applyPrimaryButton(apply);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                ThemeManager.saveColor(activity, mode[0], seed[0]);
                dialog.dismiss();
                MainActivity.setPendingTab(4);
                activity.recreate();
            }
        });

        show(activity, dialog, 360, 0.9f);
    }

    private interface PresetListener {
        void onPreset(int color);
    }

    private static void buildPresets(final Activity activity, LinearLayout container,
                                     final PresetListener listener) {
        LinearLayout row = null;
        for (int i = 0; i < ThemeManager.PRESET_COLORS.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                container.addView(row);
            }
            final int color = ThemeManager.PRESET_COLORS[i];
            FrameLayout cell = new FrameLayout(activity);
            LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(
                0, ThemeManager.dp(48), 1f);
            cell.setLayoutParams(cellParams);

            final View circle = new View(activity);
            FrameLayout.LayoutParams circleParams = new FrameLayout.LayoutParams(
                ThemeManager.dp(40), ThemeManager.dp(40), Gravity.CENTER);
            circle.setLayoutParams(circleParams);
            circle.setBackground(ThemeManager.swatch(color, false));
            cell.addView(circle);

            final ImageView check = new ImageView(activity);
            FrameLayout.LayoutParams checkParams = new FrameLayout.LayoutParams(
                ThemeManager.dp(20), ThemeManager.dp(20), Gravity.CENTER);
            check.setLayoutParams(checkParams);
            check.setImageResource(R.drawable.ic_check);
            check.setImageTintList(ColorStateList.valueOf(Color.WHITE));
            GradientDrawable badge = new GradientDrawable();
            badge.setShape(GradientDrawable.OVAL);
            badge.setColor(0x66000000);
            check.setBackground(badge);
            check.setPadding(ThemeManager.dp(3), ThemeManager.dp(3),
                ThemeManager.dp(3), ThemeManager.dp(3));
            check.setVisibility(View.GONE);
            cell.addView(check);

            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    listener.onPreset(color);
                }
            });
            row.addView(cell);
        }
    }

    private static void updateColorPreview(View preview, TextView name, TextView hex,
                                           ImageView defaultCheck, LinearLayout presetRows,
                                           String mode, int color) {
        preview.setBackground(ThemeManager.swatch(color, true));
        if (ThemeManager.MODE_DEFAULT.equals(mode)) {
            name.setText(R.string.color_default_name);
        } else if (ThemeManager.MODE_CUSTOM.equals(mode)) {
            name.setText(R.string.color_custom);
        } else {
            name.setText(presetName(name.getContext(), color));
        }
        hex.setText(String.format(Locale.US, "#%06X", 0xFFFFFF & color));
        defaultCheck.setVisibility(ThemeManager.MODE_DEFAULT.equals(mode)
            ? View.VISIBLE : View.INVISIBLE);
        updatePresetChecks(presetRows, mode, color);
    }

    private static String presetName(android.content.Context context, int color) {
        int[] names = {
            R.string.color_blue, R.string.color_green, R.string.color_teal,
            R.string.color_purple, R.string.color_pink, R.string.color_orange,
            R.string.color_red, R.string.color_indigo
        };
        for (int i = 0; i < ThemeManager.PRESET_COLORS.length; i++) {
            if (ThemeManager.PRESET_COLORS[i] == color) {
                return context.getString(names[i]);
            }
        }
        return context.getString(R.string.color_custom);
    }

    private static void updatePresetChecks(LinearLayout container, String mode, int color) {
        boolean preset = ThemeManager.MODE_PRESET.equals(mode);
        int index = 0;
        for (int i = 0; i < container.getChildCount(); i++) {
            View child = container.getChildAt(i);
            if (!(child instanceof LinearLayout)) {
                continue;
            }
            LinearLayout row = (LinearLayout) child;
            for (int j = 0; j < row.getChildCount(); j++) {
                View cell = row.getChildAt(j);
                if (!(cell instanceof FrameLayout) || ((FrameLayout) cell).getChildCount() < 2) {
                    continue;
                }
                View check = ((FrameLayout) cell).getChildAt(1);
                boolean selected = preset && index < ThemeManager.PRESET_COLORS.length
                    && ThemeManager.PRESET_COLORS[index] == color;
                check.setVisibility(selected ? View.VISIBLE : View.GONE);
                index++;
            }
        }
    }

    private static void setHueGradient(View view) {
        int[] colors = new int[13];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = Color.HSVToColor(new float[]{i * 30f, 1f, 1f});
        }
        GradientDrawable gradient = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT, colors);
        gradient.setCornerRadius(ThemeManager.dp(6));
        view.setBackground(gradient);
    }

    private static void updateSaturationGradient(View view, int hue) {
        int[] colors = new int[]{
            Color.WHITE,
            Color.HSVToColor(new float[]{hue % 360, 1f, 1f})
        };
        GradientDrawable gradient = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT, colors);
        gradient.setCornerRadius(ThemeManager.dp(6));
        view.setBackground(gradient);
    }

    private static void applySeekBar(SeekBar bar) {
        bar.setThumbTintList(ColorStateList.valueOf(ThemeManager.primary()));
    }

    private static void show(Activity activity, Dialog dialog, int widthDp, float heightRatio) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.42f);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
        if (window == null) {
            return;
        }
        int screenWidth = activity.getResources().getDisplayMetrics().widthPixels;
        int screenHeight = activity.getResources().getDisplayMetrics().heightPixels;
        boolean watch = (activity.getResources().getConfiguration().uiMode
            & android.content.res.Configuration.UI_MODE_TYPE_MASK)
            == android.content.res.Configuration.UI_MODE_TYPE_WATCH;
        int margin = ThemeManager.dp(watch ? 16 : 32);
        int width = Math.min(screenWidth - margin, ThemeManager.dp(widthDp));
        int height;
        if (watch) {
            height = Math.min((int) (screenHeight * 0.9f), screenHeight - ThemeManager.dp(16));
        } else if (heightRatio > 0f) {
            height = Math.min((int) (screenHeight * heightRatio), screenHeight - ThemeManager.dp(64));
        } else {
            height = WindowManager.LayoutParams.WRAP_CONTENT;
        }
        window.setLayout(width, height);
        window.setGravity(Gravity.CENTER);
    }
}
