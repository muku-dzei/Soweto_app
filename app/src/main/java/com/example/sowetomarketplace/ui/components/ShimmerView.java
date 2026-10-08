package com.example.sowetomarketplace.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.sowetomarketplace.R;

public class ShimmerView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private LinearGradient gradient;
    private float translateX = -1f;
    private ValueAnimator animator;

    public ShimmerView(Context c) { super(c); init(); }
    public ShimmerView(Context c, @Nullable AttributeSet a) { super(c, a); init(); }
    public ShimmerView(Context c, @Nullable AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        animator = ValueAnimator.ofFloat(-1f, 1f);
        animator.setDuration(1400);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> { translateX = (float) a.getAnimatedValue(); invalidate(); });
        animator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        int light  = ContextCompat.getColor(getContext(), R.color.surface);
        int shine  = ContextCompat.getColor(getContext(), R.color.blue_50);
        gradient = new LinearGradient(0, 0, w, 0,
                new int[]{light, shine, light},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);
        paint.setShader(gradient);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (gradient == null) return;
        matrix.setTranslate(translateX * getWidth(), 0);
        gradient.setLocalMatrix(matrix);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.cancel();
    }
}