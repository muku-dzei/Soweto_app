package com.example.sowetomarketplace.ui.components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.sowetomarketplace.R;

public class AiLabelView extends View {

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density = getResources().getDisplayMetrics().density;
    private float pulse = 0f;
    private ValueAnimator animator;

    public AiLabelView(Context c) { super(c); init(); }
    public AiLabelView(Context c, @Nullable AttributeSet a) { super(c, a); init(); }
    public AiLabelView(Context c, @Nullable AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        bg.setColor(ContextCompat.getColor(getContext(), R.color.blue_100));
        glow.setColor(ContextCompat.getColor(getContext(), R.color.blue_400));
        fg.setColor(ContextCompat.getColor(getContext(), R.color.blue_800));
        fg.setTextSize(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                11f,
                getResources().getDisplayMetrics()
        ));
        fg.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        fg.setTextAlign(Paint.Align.CENTER);
        setLayerType(LAYER_TYPE_SOFTWARE, null);

        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1600);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float r = getHeight() / 2f;
        rect.set(0, 0, getWidth(), getHeight());

        glow.setAlpha((int) (60 + pulse * 80));
        canvas.drawRoundRect(
                rect.left - pulse * 3, rect.top - pulse * 3,
                rect.right + pulse * 3, rect.bottom + pulse * 3,
                r + pulse * 3, r + pulse * 3, glow);

        canvas.drawRoundRect(rect, r, r, bg);
        Paint.FontMetrics fm = fg.getFontMetrics();
        float baseline = (getHeight() - fm.descent - fm.ascent) / 2f + fm.ascent / 2f;
        canvas.drawText("AI", getWidth() / 2f, baseline + 3f, fg);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int desiredW = (int) (44 * density);
        int desiredH = (int) (22 * density);
        setMeasuredDimension(resolveSize(desiredW, w), resolveSize(desiredH, h));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) animator.cancel();
    }
}