package com.xiaofiovo.lspguard.container.container;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The component the system actually launches. The client-side hook normally replaces the
 * ActivityClientRecord with the target activity before this class is instantiated, so this
 * screen is only a fallback when the hook could not be installed.
 */
public final class StubActivity extends Activity {

    public static final String EXTRA_ORIGINAL_INTENT =
        "com.xiaofiovo.lspguard.container.extra.ORIGINAL_INTENT";
    public static final String EXTRA_TARGET_PACKAGE =
        "com.xiaofiovo.lspguard.container.extra.TARGET_PACKAGE";
    public static final String EXTRA_TARGET_CLASS =
        "com.xiaofiovo.lspguard.container.extra.TARGET_CLASS";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String targetPackage = getIntent() == null ? null
            : getIntent().getStringExtra(EXTRA_TARGET_PACKAGE);
        String targetClass = getIntent() == null ? null
            : getIntent().getStringExtra(EXTRA_TARGET_CLASS);

        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(padding, padding, padding, padding);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("容器内核未就绪");
        title.setTextSize(22);
        title.setTextColor(0xFF202124);
        root.addView(title);

        TextView detail = new TextView(this);
        detail.setText("目标 Activity 没有被重写。\n"
            + (targetPackage == null ? "" : targetPackage + "\n")
            + (targetClass == null ? "" : targetClass));
        detail.setTextSize(14);
        detail.setTextColor(0xFF5F6368);
        detail.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = padding / 2;
        root.addView(detail, detailParams);

        Button close = new Button(this);
        close.setText("返回容器");
        close.setAllCaps(false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = padding;
        root.addView(close, buttonParams);

        setContentView(root);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }
}
