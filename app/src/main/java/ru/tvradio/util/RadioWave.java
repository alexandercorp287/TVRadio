package ru.tvradio.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Зрительная «волна» для радио: несколько синусоид с плавной анимацией.
 * Ничего не декодирует, просто рисует — почти не грузит процессор.
 */
public class RadioWave extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start = SystemClock.uptimeMillis();
    private boolean running = false;

    private final float[] levels = {0.55f, 0.85f, 0.42f, 0.7f, 0.3f};

    public RadioWave(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(dp(3));
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(dp(1.4f));
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startRunning();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopRunning();
        super.onDetachedFromWindow();
    }

    public void startRunning() {
        if (running) return;
        running = true;
        start = SystemClock.uptimeMillis();
        invalidate();
    }

    public void stopRunning() {
        running = false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        // фон — глубокий градиент
        Paint bg = new Paint();
        LinearGradient g = new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0B0D12, 0xFF111A2B, 0xFF0B0D12},
                null, Shader.TileMode.CLAMP);
        bg.setShader(g);
        canvas.drawRect(0, 0, w, h, bg);

        float t = (SystemClock.uptimeMillis() - start) / 1000f;

        // 5 волн разного цвета и скорости
        int[] colors = {
                0xCC5FB3FF, 0xAA8B6CFF, 0xAA39E6C3, 0x88FF7AC6, 0x665FB3FF
        };
        float[] speed = {1.0f, 1.35f, 0.75f, 1.6f, 0.55f};
        float[] freq = {1.2f, 1.8f, 0.9f, 2.4f, 0.7f};

        for (int i = 0; i < levels.length; i++) {
            line.setColor(colors[i]);
            glow.setColor(Color.argb(60, Color.red(colors[i]), Color.green(colors[i]), Color.blue(colors[i])));
            glow.setStrokeWidth(dp(1.4f + i));

            float amp = h * 0.22f * (levels[i] + 0.25f * (float) Math.sin(t * 0.9f + i));
            float mid = h / 2f + (float) Math.sin(t * 0.6f + i * 1.7f) * h * 0.06f;
            float phase = t * speed[i] * 2f * (float) Math.PI;

            android.graphics.Path p = new android.graphics.Path();
            float step = Math.max(2f, w / 220f);
            boolean first = true;
            for (float x = 0; x <= w; x += step) {
                float k = x / w;
                float y = mid + (float) Math.sin(k * freq[i] * 2f * Math.PI + phase) * amp
                        * (0.55f + 0.45f * (float) Math.sin(k * Math.PI));
                if (first) { p.moveTo(x, y); first = false; } else { p.lineTo(x, y); }
            }
            canvas.drawPath(p, glow);
            canvas.drawPath(p, line);
        }

        if (running) postInvalidateOnAnimation();
    }
}
