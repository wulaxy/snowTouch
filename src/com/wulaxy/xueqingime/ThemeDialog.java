package com.wulaxy.xueqingime;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.TextView;

/**
 * 统一确认弹窗主题:AlertDialog 的卡片底/描边/标题/正文/按钮色
 * 全部取当前 Theme 色板,深色与自定义主题下与设置页配色一致。
 */
public final class ThemeDialog {
    private ThemeDialog() {}

    public static AlertDialog show(Activity activity, String title,
                                   String msg, Runnable ok) {
        AlertDialog d = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("确定", (dialog, which) -> {
                    if (ok != null) ok.run();
                })
                .setNegativeButton("取消", null)
                .create();
        d.show();
        style(activity, d);
        return d;
    }

    /** 弹窗显示后按当前 Theme 上色;所有 AlertDialog 调用点都走这里。 */
    static void style(Context context, AlertDialog d) {
        if (d == null) return;
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(cardBg(context));
        }
        int titleId = context.getResources().getIdentifier(
                "alertTitle", "id", "android");
        TextView title = titleId != 0 ? d.findViewById(titleId) : null;
        if (title == null) title = d.findViewById(android.R.id.title);
        if (title != null) title.setTextColor(Theme.INK);
        TextView msg = d.findViewById(android.R.id.message);
        if (msg != null) msg.setTextColor(Theme.MUTED);
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        if (pos != null) pos.setTextColor(Theme.BLUE_DEEP);
        Button neg = d.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (neg != null) neg.setTextColor(Theme.MUTED);
        Button neu = d.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (neu != null) neu.setTextColor(Theme.MUTED);
    }

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static GradientDrawable cardBg(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(c, 18));
        g.setColor(Theme.CARD);
        g.setStroke(Math.max(1, dp(c, 1)), Theme.LINE);
        return g;
    }
}
