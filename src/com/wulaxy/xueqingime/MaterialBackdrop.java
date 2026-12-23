package com.wulaxy.xueqingime;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * 材质背景:渐变底 + 纹理/质感 + 圆角描边(悬浮外框/键盘底/预览共用)。
 * 纯绘制,不改任何输入逻辑;颜色全部由 Theme 传入。
 */
public final class MaterialBackdrop extends Drawable {
    public int topColor = 0xFFFFFFFF;
    public int bottomColor = 0xFFFFFFFF;
    public int strokeColor = 0;
    public int textureTint = 0xFF3D567A;
    public int sheenColor = 0xFFFFFFFF;
    public float radiusDp = 0f;
    public float strokeDp = 0f;
    public int texture = Theme.TEXTURE_NONE;
    public int layer = Theme.LAYER_FLAT;
    public float density = 1f;
    /** 悬浮外框内缘高光/暗边(可选)。 */
    public boolean frameInset = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public void configure(int top, int bottom, int stroke,
                          float radiusDp, float strokeDp, int texture,
                          int textureTint, int sheenColor, int layer,
                          float density, boolean frameInset) {
        this.topColor = top;
        this.bottomColor = bottom;
        this.strokeColor = stroke;
        this.radiusDp = Math.max(0f, radiusDp);
        this.strokeDp = Math.max(0f, strokeDp);
        this.texture = texture;
        this.textureTint = textureTint;
        this.sheenColor = sheenColor;
        this.layer = layer;
        this.density = density <= 0f ? 1f : density;
        this.frameInset = frameInset;
        invalidateSelf();
    }

    private float dp(float v) {
        return v * density;
    }

    @Override
    public void draw(Canvas canvas) {
        android.graphics.Rect b = getBounds();
        if (b.isEmpty()) return;
        rect.set(b.left, b.top, b.right, b.bottom);
        float rad = Math.min(dp(radiusDp), Math.min(rect.width(), rect.height()) / 2f);
        paint.setStyle(Paint.Style.FILL);
        if (topColor == bottomColor) {
            paint.setShader(null);
            paint.setColor(topColor);
        } else {
            paint.setShader(new LinearGradient(rect.left, rect.top,
                    rect.left, rect.bottom, topColor, bottomColor,
                    Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(rect, rad, rad, paint);
        paint.setShader(null);
        if (texture != Theme.TEXTURE_NONE) {
            MaterialTexture.draw(canvas, rect, rad, texture, density,
                    textureTint, sheenColor);
        }
        // 键面层次:外框微凸/内凹描边,轻量不抢内容
        if (frameInset && layer == Theme.LAYER_RAISED) {
            float inset = dp(1f);
            rect.inset(inset, inset);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, dp(0.8f)));
            paint.setColor(withAlpha(sheenColor, 0x66));
            canvas.drawRoundRect(rect, Math.max(0f, rad - inset), 
                    Math.max(0f, rad - inset), paint);
            rect.inset(-inset, -inset);
            paint.setStyle(Paint.Style.FILL);
        } else if (frameInset && layer == Theme.LAYER_INSET) {
            float inset = dp(2f);
            rect.inset(inset, inset);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, dp(1f)));
            paint.setColor(withAlpha(textureTint, 0x33));
            canvas.drawRoundRect(rect, Math.max(0f, rad - inset),
                    Math.max(0f, rad - inset), paint);
            rect.inset(-inset, -inset);
            paint.setStyle(Paint.Style.FILL);
        }
        if (strokeDp > 0f && Color.alpha(strokeColor) != 0) {
            float sw = Math.max(1f, dp(strokeDp));
            float h = sw / 2f;
            rect.inset(h, h);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(sw);
            paint.setColor(strokeColor);
            canvas.drawRoundRect(rect, Math.max(0f, rad - h),
                    Math.max(0f, rad - h), paint);
            rect.inset(-h, -h);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter cf) {
        paint.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.TRANSLUCENT;
    }
}

/**
 * 材质纹理绘制静态工具:纸感细纹/点阵/斜向光泽。
 * 预览小键盘与实际键盘共用同一套纹理参数,观感一致。
 */
final class MaterialTexture {
    private MaterialTexture() {}

    static void draw(Canvas canvas, RectF rect, float radiusPx, int texture,
                     float density, int tint, int sheen) {
        if (texture == Theme.TEXTURE_NONE || rect.isEmpty()) return;
        Path clip = new Path();
        clip.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(clip);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        int width = Math.max(1, (int) rect.width());
        int height = Math.max(1, (int) rect.height());
        if (texture == Theme.TEXTURE_PAPER) {
            // 纸感:细横向纤维纹,密度随 dp,低对比不糊字
            p.setColor(withAlpha(tint, 0x12));
            p.setStrokeWidth(Math.max(1f, 0.7f * density));
            float step = Math.max(3f, 4.2f * density);
            int i = 0;
            for (float y = rect.top + 1f; y < rect.bottom; y += step) {
                float off = ((i * 37) % 23) * density;
                float x0 = rect.left + off;
                float x1 = Math.min(rect.right, x0 + 18f * density);
                if (x0 < rect.right) {
                    canvas.drawLine(x0, y, x1, y, p);
                }
                i++;
            }
            p.setColor(withAlpha(tint, 0x0E));
            for (float y = rect.top + 2f; y < rect.bottom; y += step * 2.3f) {
                for (float x = rect.left + 3f; x < rect.right;
                     x += 11f * density) {
                    canvas.drawCircle(x, y, Math.max(0.5f, 0.65f * density), p);
                }
            }
        } else if (texture == Theme.TEXTURE_DOTS) {
            // 点阵:规则细点,像纸面压纹
            p.setColor(withAlpha(tint, 0x22));
            float step = Math.max(4f, 6f * density);
            float rad = Math.max(0.55f, 0.7f * density);
            for (float y = rect.top + step / 2f; y < rect.bottom; y += step) {
                for (float x = rect.left + step / 2f; x < rect.right;
                     x += step) {
                    canvas.drawCircle(x, y, rad, p);
                }
            }
        } else if (texture == Theme.TEXTURE_SHEEN) {
            // 斜向柔光:一条宽光带 + 底部淡影,微光泽不刺眼
            p.setShader(new LinearGradient(rect.left, rect.top,
                    rect.right, rect.bottom,
                    new int[]{withAlpha(sheen, 0x2E),
                            withAlpha(sheen, 0x00),
                            withAlpha(tint, 0x12)},
                    new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(rect, p);
            p.setShader(null);
        }
        canvas.restoreToCount(save);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }
}
