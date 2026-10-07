package com.example.sowetomarketplace.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.sowetomarketplace.R;

public class HeartBurstView extends View {

    private final Paint heart = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float progress = 0f; // 0 = hidden, 1 = peak
    private ValueAnimator animator;

    public HeartBurstView(Context c) { super(c); init(); }
    public HeartBurstView(Context c, @Nullable AttributeSet a) { super(c, a); init(); }
    public HeartBurstView(Context c, @Nullable AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        heart.setColor(ContextCompat.getColor(getContext(), R.color.like_red));
        heart.setStyle(Paint.Style.FILL);
        setAlpha(0f);
    }

    public void burst() {
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(650);
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            float a1 = progress < 0.3f ? progress / 0.3f : 1f;
            float a2 = progress < 0.6f ? 1f : 1f - (progress - 0.6f) / 0.4f;
            setAlpha(Math.max(0f, Math.min(a1, a2)));
            float scale = 0.6f + 0.4f * (float) Math.sin(progress * Math.PI / 2);
            setScaleX(scale);
            setScaleY(scale);
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float s = Math.min(w, h) * 0.42f;

        path.reset();
        path.moveTo(cx, cy + s * 0.7f);
        path.cubicTo(cx - s * 1.3f, cy - s * 0.2f,
                cx - s * 0.4f, cy - s * 1.1f,
                cx, cy - s * 0.4f);
        path.cubicTo(cx + s * 0.4f, cy - s * 1.1f,
                cx + s * 1.3f, cy - s * 0.2f,
                cx, cy + s * 0.7f);
        path.close();

        canvas.drawPath(path, heart);
    }
}