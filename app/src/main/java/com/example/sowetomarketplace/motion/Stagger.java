package com.example.sowetomarketplace.motion;

import android.animation.ObjectAnimator;
import android.view.View;
import androidx.annotation.Nullable;

import java.util.Collection;

public final class Stagger {

    private Stagger() {
        throw new AssertionError("No Stagger instances allowed");
    }

    /**
     * Fade + lift in, staggered by index. Use after data loads.
     * Every view starts invisible at +24dp; animates to visible at 0dp.
     */
    public static void fadeUpAll(@Nullable View... views) {
        if (views == null) return;
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            if (v == null) continue;

            v.animate().cancel();
            v.setVisibility(View.VISIBLE);
            v.setAlpha(0f);
            v.setTranslationY(Motion.getLiftPx(v.getContext()));
            v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * Motion.STAGGER)
                    .setDuration(Motion.SLOW)
                    .setInterpolator(Motion.EASE_OUT)
                    .start();
        }
    }

    /**
     * Overload accepting a collection of views.
     */
    public static void fadeUpAll(@Nullable Collection<? extends View> views) {
        if (views == null) return;
        fadeUpAll(views.toArray(new View[0]));
    }

    /**
     * Convenience pop-in with no delay.
     */
    public static void popIn(@Nullable View v) {
        popIn(v, 0L);
    }

    public static void popIn(@Nullable View v, long delayMs) {
        if (v == null) return;

        v.animate().cancel();
        v.setVisibility(View.VISIBLE);
        v.setScaleX(Motion.SCALE_IN);
        v.setScaleY(Motion.SCALE_IN);
        v.setAlpha(0f);
        v.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(delayMs)
                .setDuration(Motion.BASE)
                .setInterpolator(Motion.EASE_OVER)
                .start();
    }

    /**
     * Horizontal input error shake, self-contained without XML dependencies.
     */
    public static void shake(@Nullable View v) {
        if (v == null) return;

        v.animate().cancel();
        v.clearAnimation();

        float deltaPx = Motion.dpToPx(v.getContext(), 8f);
        ObjectAnimator animator = ObjectAnimator.ofFloat(
                v,
                View.TRANSLATION_X,
                0f, -deltaPx, deltaPx, -deltaPx * 0.75f, deltaPx * 0.75f, -deltaPx * 0.5f, deltaPx * 0.5f, 0f
        );
        animator.setDuration(Motion.BASE);
        animator.setInterpolator(Motion.EASE_OUT);
        animator.start();
    }

    public static void pulse(@Nullable View v) {
        if (v == null) return;

        v.animate().cancel();
        v.animate()
                .scaleX(1.06f)
                .scaleY(1.06f)
                .setDuration(Motion.FAST)
                .withEndAction(() -> {
                    if (v.isAttachedToWindow()) {
                        v.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(Motion.BASE)
                                .setInterpolator(Motion.EASE_OVER)
                                .start();
                    }
                })
                .start();
    }
}
