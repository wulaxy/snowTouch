package com.wulaxy.xueqingime;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/**
 * 主题小键盘预览(设置页):按给定色板即时画一个迷你键盘,
 * 候选行、字母键、功能键、动作键、分割线一起看整体效果。
 * 只画示意,不参与输入。
 */
public final class ThemePreviewView extends View {
    private Theme.Palette p = Theme.BLUE_WHITE;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final RectF shadow = new RectF();

    public ThemePreviewView(Context c) {
        super(c);
    }

    public ThemePreviewView(Context c, AttributeSet attrs) {
        super(c, attrs);
    }

    public void setPalette(Theme.Palette palette) {
        p = palette == null ? Theme.BLUE_WHITE : palette;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        // 底:材质包渐变/纹理/外框描边(与键盘、悬浮外框同一套参数)
        float rad = dp(12);
        int textureTint = p.line;
        if (p.texture != Theme.TEXTURE_NONE) textureTint = p.muted;
        paint.setStyle(Paint.Style.FILL);
        if (p.bgTop == p.bg) {
            paint.setShader(null);
            paint.setColor(p.bg);
        } else {
            paint.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                    p.bgTop, p.bg, android.graphics.Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(0, 0, w, h, rad, rad, paint);
        paint.setShader(null);
        r.set(0, 0, w, h);
        if (p.texture != Theme.TEXTURE_NONE) {
            MaterialTexture.draw(canvas, r, rad, p.texture,
                    getResources().getDisplayMetrics().density,
                    textureTint, p.onPrimary);
        }

        float topH = dp(18);
        paint.setColor(p.topbar);
        canvas.drawRoundRect(0, 0, w, topH, rad, rad, paint);
        paint.setColor(p.topbar);
        canvas.drawRect(0, topH / 2f, w, topH, paint);
        // 候选行:首选主色,其余次要灰
        textPaint.setTypeface(Typeface.DEFAULT);
        textPaint.setTextSize(dp(7.5f));
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setColor(p.primaryDeep);
        canvas.drawText("你好", dp(8), topH * 0.72f, textPaint);
        textPaint.setColor(p.muted);
        canvas.drawText("世界", dp(30), topH * 0.72f, textPaint);
        canvas.drawText("再见", dp(52), topH * 0.72f, textPaint);

        float pad = dp(5);
        float gap = dp(1.6f);
        float keyTop = topH + pad;
        float rowsH = h - keyTop - pad - dp(2);
        float rowH = (rowsH - gap * 3) / 4f;
        float kw = (w - pad * 2 - gap * 9) / 10f;
        drawRow(canvas, pad, keyTop, kw, rowH, gap, 10,
                new int[]{3, 10, 10, 10});
        keyTop += rowH + gap;
        drawRow(canvas, pad + (kw + gap) * 0.5f, keyTop, kw, rowH, gap, 9,
                new int[]{3, 9, 9, 9});
        keyTop += rowH + gap;
        // 第三行:Shift + 7 字母 + 退格
        float rw = (w - pad * 2);
        float thirdUnit = rw / 9f;
        key(canvas, pad, keyTop, thirdUnit * 1.3f - gap, rowH, p.func, "⇧");
        for (int i = 0; i < 7; i++) {
            key(canvas, pad + (thirdUnit * 1.3f) + i * (thirdUnit - gap),
                    keyTop, thirdUnit - gap * 2, rowH, p.key,
                    String.valueOf("zxcvbnm".charAt(i)));
        }
        key(canvas, pad + rw - thirdUnit * 1.3f, keyTop,
                thirdUnit * 1.3f - gap, rowH, p.func, "⌫");
        keyTop += rowH + gap;
        // 底行:123 / 空格 / 换行
        key(canvas, pad, keyTop, thirdUnit, rowH, p.func, "123");
        key(canvas, pad + thirdUnit, keyTop, rw - thirdUnit * 2.4f,
                rowH, p.key, "");
        key(canvas, pad + rw - thirdUnit * 1.4f, keyTop,
                thirdUnit * 1.4f, rowH, p.primary, "↵");
        // 外框:描边开关+材质包形状圆角
        if (p.outline) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(0.8f));
            paint.setColor(p.line);
            canvas.drawRoundRect(dp(0.5f), dp(0.5f), w - dp(0.5f),
                    h - dp(0.5f), rad, rad, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawRow(Canvas c, float x, float y, float kw, float rowH,
                         float gap, int n, int[] kinds) {
        for (int i = 0; i < n; i++) {
            float kx = x + i * (kw + gap);
            int fill = (i < kinds[0] && kinds[0] < 10) ? p.func : p.key;
            key(c, kx, y, kw, rowH, fill,
                    String.valueOf("qwertyuiop".charAt(i)));
        }
    }

    private void key(Canvas c, float x, float y, float w, float h,
                     int fill, String label) {
        if (w <= 0) return;
        float rad;
        if (p.shape == Theme.SHAPE_CAPSULE) {
            rad = h / 2f;
        } else if (p.shape == Theme.SHAPE_SQUARE) {
            rad = Math.min(dp(3f), h / 2f);
        } else {
            rad = Math.min(dp(p.keyRadiusDp), h / 2f);
        }
        if (p.shadowOn) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(p.shadow);
            float lift = p.layer == Theme.LAYER_FLAT ? dp(1.2f) : dp(1.6f);
            shadow.set(x, y + lift, x + w, y + h + lift);
            c.drawRoundRect(shadow, rad, rad, paint);
        }
        r.set(x, y, x + w, y + h);
        paint.setShader(null);
        if (p.layer == Theme.LAYER_RAISED && fill == p.key) {
            // 键面微凸:上亮下暗的轻渐变
            paint.setShader(new android.graphics.LinearGradient(0, y, 0,
                    y + h, Theme.shift(fill, 0.10), Theme.shift(fill, -0.05),
                    android.graphics.Shader.TileMode.CLAMP));
            c.drawRoundRect(r, rad, rad, paint);
            paint.setShader(null);
        } else {
            paint.setColor(p.layer == Theme.LAYER_INSET && fill == p.key
                    ? Theme.shift(fill, -0.04) : fill);
            c.drawRoundRect(r, rad, rad, paint);
        }
        if (p.texture != Theme.TEXTURE_NONE && fill != p.primary) {
            MaterialTexture.draw(c, r, rad, p.texture,
                    getResources().getDisplayMetrics().density,
                    p.muted, p.onPrimary);
        }
        if (p.layer == Theme.LAYER_INSET && fill != p.primary) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(0.7f));
            paint.setColor(Theme.mix(p.line, 0xFF000000, 0.15));
            c.drawRoundRect(r, rad, rad, paint);
        }
        if (p.outline) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(0.6f));
            paint.setColor(p.line);
            c.drawRoundRect(r, rad, rad, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        if (label == null || label.isEmpty()) return;
        boolean primary = fill == p.primary;
        textPaint.setColor(primary ? p.onPrimary : p.ink);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(7f));
        textPaint.setTypeface(Typeface.DEFAULT);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        c.drawText(label, x + w / 2f,
                y + h / 2f - (fm.ascent + fm.descent) / 2f, textPaint);
    }
}
