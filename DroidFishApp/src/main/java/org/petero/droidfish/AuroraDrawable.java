package org.petero.droidfish;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Dark backdrop with soft coloured light blobs that the glass panels sit on. */
public class AuroraDrawable extends Drawable {
    private static final int BASE = 0xFF07080F;
    private final int c1, c2;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader[] shaders = new Shader[0];

    public AuroraDrawable(int primary, int secondary) {
        c1 = primary & 0x00FFFFFF;
        c2 = secondary & 0x00FFFFFF;
    }

    private static Shader blob(float x, float y, float r, int rgb, int alpha) {
        return new RadialGradient(x, y, r, (alpha << 24) | rgb, rgb, Shader.TileMode.CLAMP);
    }

    private static int mix(int a, int b) {
        int r = (((a >> 16) & 0xFF) + ((b >> 16) & 0xFF)) / 2;
        int g = (((a >> 8) & 0xFF) + ((b >> 8) & 0xFF)) / 2;
        int bl = ((a & 0xFF) + (b & 0xFF)) / 2;
        return (r << 16) | (g << 8) | bl;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float w = Math.max(1, b.width());
        float h = Math.max(1, b.height());
        shaders = new Shader[] {
            blob(b.left + w * 0.08f, b.top + h * 0.04f, w * 1.10f, c1, 0x88),
            blob(b.left + w * 0.98f, b.top + h * 0.97f, w * 1.05f, c2, 0x70),
            blob(b.left + w * 0.02f, b.top + h * 0.62f, w * 0.80f, mix(c1, c2), 0x48),
            blob(b.left + w * 0.95f, b.top + h * 0.30f, w * 0.70f, c1, 0x38),
        };
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        paint.setShader(null);
        paint.setColor(BASE);
        canvas.drawRect(b, paint);
        for (Shader s : shaders) {
            paint.setShader(s);
            canvas.drawRect(b, paint);
        }
        paint.setShader(null);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter colorFilter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
