package com.earnzone.app.ui.earn;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.earnzone.app.data.model.SpinConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom Canvas Spin Wheel built dynamically from spinConfig/main segments.
 * Smoothly animates to the exact segment index returned by the spinWheel Cloud Function.
 */
public class SpinWheelView extends View {

    private final List<SpinConfig.Segment> segments = new ArrayList<>();
    private final Paint slicePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF wheelBounds = new RectF();
    private float currentRotationDeg = 0f;

    private static final int[] FALLBACK_COLORS = {
            Color.parseColor("#0B7A4B"),
            Color.parseColor("#E8A417"),
            Color.parseColor("#0E945B"),
            Color.parseColor("#D9940A"),
            Color.parseColor("#075634"),
            Color.parseColor("#F5B82E")
    };

    public SpinWheelView(Context context) {
        super(context);
        init();
    }

    public SpinWheelView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SpinWheelView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(Color.parseColor("#FFD54F"));
        borderPaint.setStrokeWidth(12f);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);

        centerPaint.setStyle(Paint.Style.FILL);
        centerPaint.setColor(Color.parseColor("#FFD54F"));

        setSegments(new SpinConfig().getEffectiveSegments());
    }

    public void setSegments(@NonNull List<SpinConfig.Segment> newSegments) {
        segments.clear();
        segments.addAll(newSegments);
        invalidate();
    }

    public int getSegmentCount() {
        return segments.size();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (segments.isEmpty()) return;

        float size = Math.min(getWidth(), getHeight());
        float padding = 18f;
        float radius = (size / 2f) - padding;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;

        wheelBounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
        float sweep = 360f / segments.size();
        textPaint.setTextSize(Math.max(28f, radius * 0.14f));

        // Draw slices starting from -90 deg (12 o'clock top pointer)
        for (int i = 0; i < segments.size(); i++) {
            SpinConfig.Segment seg = segments.get(i);
            float startAngle = -90f + (i * sweep);
            slicePaint.setColor(parseSegmentColor(seg.color, i));
            canvas.drawArc(wheelBounds, startAngle, sweep, true, slicePaint);

            // Draw label along slice bisector
            float midAngleDeg = startAngle + (sweep / 2f);
            double midRad = Math.toRadians(midAngleDeg);
            float labelRadius = radius * 0.65f;
            float tx = cx + (float) (labelRadius * Math.cos(midRad));
            float ty = cy + (float) (labelRadius * Math.sin(midRad));

            canvas.save();
            canvas.rotate(midAngleDeg + 90f, tx, ty);
            String label = (seg.label != null && !seg.label.isEmpty())
                    ? seg.label
                    : String.valueOf(seg.coins);
            canvas.drawText(label, tx, ty + (textPaint.getTextSize() / 3f), textPaint);
            canvas.restore();
        }

        // Outer gold rim
        canvas.drawCircle(cx, cy, radius, borderPaint);

        // Center gold hub
        canvas.drawCircle(cx, cy, radius * 0.16f, centerPaint);
        slicePaint.setColor(Color.parseColor("#0A5C3B"));
        canvas.drawCircle(cx, cy, radius * 0.11f, slicePaint);
    }

    /**
     * Rotates the wheel clockwise so that targetSegmentIndex lands directly under the top 12-o'clock pointer.
     */
    public void spinToSegment(int targetSegmentIndex, @Nullable Runnable onComplete) {
        if (segments.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return;
        }
        int safeIdx = ((targetSegmentIndex % segments.size()) + segments.size()) % segments.size();
        float sweep = 360f / segments.size();

        // Center of segment i is drawn at (-90 + i*sweep + sweep/2).
        // Rotating view clockwise by R moves it to (-90 + i*sweep + sweep/2 + R).
        // To align at top (-90), we need R ≡ -(i*sweep + sweep/2) (mod 360).
        float desiredMod = (360f - ((safeIdx * sweep) + (sweep / 2f)) % 360f) % 360f;
        float currentMod = ((currentRotationDeg % 360f) + 360f) % 360f;
        float delta = (desiredMod - currentMod + 360f) % 360f;
        float targetDeg = currentRotationDeg + (360f * 6) + delta;

        ObjectAnimator animator = ObjectAnimator.ofFloat(this, View.ROTATION, currentRotationDeg, targetDeg);
        animator.setDuration(4200L);
        animator.setInterpolator(new DecelerateInterpolator(2.6f));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                currentRotationDeg = targetDeg % 360f;
                setRotation(currentRotationDeg);
                if (onComplete != null) onComplete.run();
            }
        });
        animator.start();
    }

    private int parseSegmentColor(@Nullable String hex, int index) {
        if (hex != null && !hex.trim().isEmpty()) {
            try {
                return Color.parseColor(hex.trim());
            } catch (IllegalArgumentException ignored) {}
        }
        return FALLBACK_COLORS[index % FALLBACK_COLORS.length];
    }
}
