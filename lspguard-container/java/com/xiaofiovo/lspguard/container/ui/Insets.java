package com.xiaofiovo.lspguard.container.ui;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;

public final class Insets {

    private Insets() {
    }

    public static void apply(Activity activity, View root, final View topBar,
                             final View bottomNav, final View content) {
        Window window = activity.getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        if (Build.VERSION.SDK_INT >= 26) {
            window.setNavigationBarColor(Color.TRANSPARENT);
            flags |= View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        } else {
            window.setNavigationBarColor(Color.parseColor("#202124"));
        }
        window.getDecorView().setSystemUiVisibility(flags);

        final int topPadding = topBar.getPaddingTop();
        final int bottomPadding = topBar.getPaddingBottom();
        final int startPadding = topBar.getPaddingStart();
        final int endPadding = topBar.getPaddingEnd();
        final int navTop = bottomNav == null ? 0 : bottomNav.getPaddingTop();
        final int navBottom = bottomNav == null ? 0 : bottomNav.getPaddingBottom();
        final int contentBottom = content.getPaddingBottom();

        if (Build.VERSION.SDK_INT >= 30) {
            Api30.edgeToEdge(window);
        }

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                int top;
                int bottom;
                int left;
                int right;
                if (Build.VERSION.SDK_INT >= 30) {
                    int[] values = Api30.insets(insets);
                    top = values[0];
                    bottom = values[1];
                    left = values[2];
                    right = values[3];
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                }
                topBar.setPaddingRelative(startPadding, topPadding + top, endPadding, bottomPadding);
                int extraBottom = Build.VERSION.SDK_INT >= 26 ? bottom : 0;
                if (bottomNav != null) {
                    bottomNav.setPadding(0, navTop, 0, navBottom + extraBottom);
                } else {
                    content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                        content.getPaddingRight(), contentBottom + extraBottom);
                }
                view.setPadding(left, 0, right, 0);
                return insets;
            }
        });

        applyBarAppearance(activity);
        root.requestApplyInsets();
        root.post(new Runnable() {
            @Override
            public void run() {
                applyBarAppearance(activity);
            }
        });
    }

    private static void applyBarAppearance(Activity activity) {
        boolean night = (activity.getResources().getConfiguration().uiMode
            & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (Build.VERSION.SDK_INT >= 30) {
            Api30.appearance(activity, night);
            return;
        }
        int flags = activity.getWindow().getDecorView().getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 23) {
            flags = night ? (flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
                : (flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        if (Build.VERSION.SDK_INT >= 26) {
            flags = night ? (flags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
                : (flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        activity.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private static final class Api30 {

        static void edgeToEdge(Window window) {
            window.setDecorFitsSystemWindows(false);
        }

        static int[] insets(WindowInsets insets) {
            android.graphics.Insets bars = insets.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[]{bars.top, bars.bottom, bars.left, bars.right};
        }

        static void appearance(Activity activity, boolean night) {
            android.view.WindowInsetsController controller =
                activity.getWindow().getInsetsController();
            if (controller == null) {
                return;
            }
            int mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            controller.setSystemBarsAppearance(night ? 0 : mask, mask);
        }
    }
}
