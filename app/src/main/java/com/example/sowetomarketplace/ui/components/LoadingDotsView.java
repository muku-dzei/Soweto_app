package com.example.sowetomarketplace.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.sowetomarketplace.R;

public class LoadingDotsView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private final float radius = 4f * density;
    private final float gap    = 5f * density;
    private float phase = 0f;
    private ValueAnimator animator;

    public LoadingDotsView(Context c) { super(c); init(); }
    public LoadingDotsView(Context c, @Nullable AttributeSet a) { super(c, a); init(); }
    public LoadingDotsView(Context c, @Nullable AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        paint.setColor(ContextCompat.getColor(getContext(), R.color.blue_600));
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1100);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cy = getHeight() / 2f;
        float cx = getPaddingStart() + radius;
        for (int i = 0; i < 3; i++) {
            float p = (phase + i * 0.33f) % 1f;
            float scale = 0.55f + 0.45f * (float) Math.abs(Math.sin(p * Math.PI));
            canvas.drawCircle(cx, cy, radius * scale, paint);
            cx += radius * 2 + gap;
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        int desiredW = (int) Math.ceil(radius * 6 + gap * 2 + getPaddingStart() + getPaddingEnd());
        int desiredH = (int) Math.ceil(radius * 2 + getPaddingTop() + getPaddingBottom());
        setMeasuredDimension(resolveSize(desiredW, w), resolveSize(desiredH, h));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.cancel();
    }
}