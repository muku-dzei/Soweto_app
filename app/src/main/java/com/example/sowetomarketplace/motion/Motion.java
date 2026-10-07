package com.example.sowetomarketplace.motion;

import android.content.Context;
import android.util.TypedValue;
import android.view.animation.Interpolator;
import androidx.annotation.NonNull;
import androidx.core.view.animation.PathInterpolatorCompat;
import androidx.dynamicanimation.animation.SpringForce;

/**
 * Central motion vocabulary. Every animation in the app pulls from here.
 * Changing a value here changes it everywhere.
 */
public final class Motion {

    private Motion() {
        throw new AssertionError("No Motion instances allowed");
    }

    // Duration in ms
    /** Toggles, checkboxes, and micro-feedback */
    public static final long INSTANT = 90L;
    /** Tooltips, subtle icon state changes */
    public static final long FAST    = 150L;
    /** Standard card expansions, view transitions */
    public static final long BASE    = 240L;
    /** Screen transitions, bottom sheet expansions */
    public static final long SLOW    = 380L;
    /** Hero shared element transitions */
    public static final long HERO    = 620L;
    /** Delay offset between staggered list items */
    public static final long STAGGER = 55L;

    // Interpolators
    /** Standard Emphasized Decelerate Easing (Cubic Bezier: [0.2, 0.0, 0.0, 1.0]) */
    public static final Interpolator EASE_OUT = PathInterpolatorCompat.create(0.2f, 0.0f, 0.0f, 1.0f);

    /** Overshoot Easing for pop-in or scale-in effects */
    public static final Interpolator EASE_OVER = PathInterpolatorCompat.create(0.175f, 0.885f, 0.320f, 1.275f);

    /** Standard Linear Out Slow In Easing (Cubic Bezier: [0.0, 0.0, 0.2, 1.0]) */
    public static final Interpolator DECELERATE = PathInterpolatorCompat.create(0.0f, 0.0f, 0.2f, 1.0f);

    // Common view state deltas
    public static final float LIFT_DP  = 24f;
    public static final float SCALE_IN = 0.94f;

    // Physics / Spring Specs (for DynamicAnimation)
    public static final float SPRING_STIFFNESS = SpringForce.STIFFNESS_MEDIUM;
    public static final float SPRING_DAMPING   = SpringForce.DAMPING_RATIO_LOW_BOUNCY;

    /**
     * Converts a DP value (such as {@link #LIFT_DP}) to screen pixels.
     */
    public static float dpToPx(@NonNull Context context, float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                context.getResources().getDisplayMetrics()
        );
    }

    /**
     * Helper to obtain the standard lift distance converted to pixels.
     */
    public static float getLiftPx(@NonNull Context context) {
        return dpToPx(context, LIFT_DP);
    }
}
