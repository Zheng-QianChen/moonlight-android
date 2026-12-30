package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.View;

import java.util.Locale;

/**
 * Compact, semi-transparent bottom-right battery watermark drawn directly on Canvas
 * with a subtle smoked-glass micro-capsule so it stays legible over bright desktops,
 * dark game scenes, and e-ink displays without relying on View.setAlpha().
 */
public class BatteryWatermarkView extends View {
    private static final int LOW_BATTERY_THRESHOLD = 20;

    private static final int COLOR_BG_NORMAL = 0x5A000000;
    private static final int COLOR_BG_LOW = 0x78000000;
    private static final int COLOR_NORMAL = 0xCCFFFFFF;
    private static final int COLOR_CHARGING_TEXT = 0xD9FFFFFF;
    private static final int COLOR_CHARGING = 0xE67EE89A;
    private static final int COLOR_LOW = 0xF2FF6B6B;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private final RectF bgRect = new RectF();
    private final RectF bodyRect = new RectF();
    private final RectF nubRect = new RectF();
    private final RectF fillRect = new RectF();
    private final Path boltPath = new Path();
    private final Rect digitBounds = new Rect();

    private float padX;
    private float padY;
    private float bgRadius;
    private float bodyWidth;
    private float bodyHeight;
    private float strokeWidth;
    private float cornerRadius;
    private float nubWidth;
    private float nubHeight;
    private float nubRadius;
    private float fillInset;
    private float fillRadius;
    private float minFillWidth;
    private float boltGap;
    private float boltWidth;
    private float boltHeight;
    private float textGap;
    private float digitCenterY;

    private int batteryPercent = -1;
    private boolean isCharging = false;
    private String percentText = "";

    public BatteryWatermarkView(Context context) {
        super(context);
        init(context);
    }

    public BatteryWatermarkView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public BatteryWatermarkView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        float d = metrics.density;

        padX = 4.0f * d;
        padY = 2.0f * d;
        bgRadius = 3.5f * d;
        bodyWidth = 14.0f * d;
        bodyHeight = 7.5f * d;
        strokeWidth = 1.0f * d;
        cornerRadius = 1.5f * d;
        nubWidth = 1.3f * d;
        nubHeight = 3.2f * d;
        nubRadius = 0.6f * d;
        fillInset = 1.5f * d;
        fillRadius = 0.6f * d;
        minFillWidth = 1.0f * d;
        boltGap = 2.0f * d;
        boltWidth = 4.5f * d;
        boltHeight = 8.0f * d;
        textGap = 2.5f * d;

        float textSizePx = 9.5f * d;
        Typeface typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        bgPaint.setStyle(Paint.Style.FILL);

        shellPaint.setStyle(Paint.Style.STROKE);
        shellPaint.setStrokeWidth(strokeWidth);
        shellPaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);

        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setTypeface(typeface);
        textPaint.setTextSize(textSizePx);
        textPaint.setFontFeatureSettings("tnum");

        textPaint.getTextBounds("8", 0, 1, digitBounds);
        digitCenterY = digitBounds.exactCenterY();

        setClickable(false);
        setFocusable(false);
    }

    public boolean hasValidBatteryState() {
        return batteryPercent >= 0;
    }

    public void clearBatteryState() {
        if (batteryPercent != -1) {
            batteryPercent = -1;
            isCharging = false;
            percentText = "";
            invalidate();
        }
    }

    public void updateBatteryState(int percent, boolean charging) {
        int clamped = Math.max(0, Math.min(100, percent));
        if (clamped == batteryPercent && charging == isCharging) {
            return;
        }

        int oldTextLen = percentText.length();
        boolean oldCharging = isCharging;

        batteryPercent = clamped;
        isCharging = charging;
        percentText = String.format(Locale.US, "%d%%", batteryPercent);

        if (percentText.length() != oldTextLen || isCharging != oldCharging) {
            requestLayout();
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        String sampleText = percentText.isEmpty() ? "100%" : percentText;
        float textWidth = textPaint.measureText(sampleText);

        float contentWidth = strokeWidth * 0.5f + bodyWidth + strokeWidth * 0.5f + nubWidth
                + (isCharging ? (boltGap + boltWidth) : 0f)
                + textGap + textWidth;
        float contentHeight = Math.max(Math.max(bodyHeight, boltHeight), digitBounds.height()) + strokeWidth;

        int desiredWidth = (int) Math.ceil(padX * 2f + contentWidth);
        int desiredHeight = (int) Math.ceil(padY * 2f + contentHeight);

        setMeasuredDimension(
                resolveSize(desiredWidth, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec)
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (batteryPercent < 0) {
            return;
        }

        float w = getWidth();
        float h = getHeight();
        float centerY = h * 0.5f;
        float x = padX + strokeWidth * 0.5f;

        boolean isLow = !isCharging && batteryPercent <= LOW_BATTERY_THRESHOLD;
        int bgColor = isLow ? COLOR_BG_LOW : COLOR_BG_NORMAL;
        int primaryColor = isLow ? COLOR_LOW : (isCharging ? COLOR_CHARGING_TEXT : COLOR_NORMAL);
        int accentColor = isCharging ? COLOR_CHARGING : primaryColor;

        // Subtle translucent dark micro-capsule background
        bgRect.set(0f, 0f, w, h);
        bgPaint.setColor(bgColor);
        canvas.drawRoundRect(bgRect, bgRadius, bgRadius, bgPaint);

        // Battery outline body
        bodyRect.set(
                x,
                centerY - bodyHeight * 0.5f,
                x + bodyWidth,
                centerY + bodyHeight * 0.5f
        );
        shellPaint.setColor(primaryColor);
        canvas.drawRoundRect(bodyRect, cornerRadius, cornerRadius, shellPaint);

        // Positive terminal nub on the right side of the battery body
        float nubLeft = bodyRect.right + strokeWidth * 0.5f;
        nubRect.set(
                nubLeft,
                centerY - nubHeight * 0.5f,
                nubLeft + nubWidth,
                centerY + nubHeight * 0.5f
        );
        fillPaint.setColor(primaryColor);
        canvas.drawRoundRect(nubRect, nubRadius, nubRadius, fillPaint);

        // Inner charge level bar
        if (batteryPercent > 0) {
            float maxFillWidth = bodyWidth - 2f * fillInset;
            float fillWidth = Math.max(minFillWidth, maxFillWidth * (batteryPercent / 100f));
            fillWidth = Math.min(fillWidth, maxFillWidth);
            fillRect.set(
                    bodyRect.left + fillInset,
                    bodyRect.top + fillInset,
                    bodyRect.left + fillInset + fillWidth,
                    bodyRect.bottom - fillInset
            );
            fillPaint.setColor(accentColor);
            canvas.drawRoundRect(fillRect, fillRadius, fillRadius, fillPaint);
        }

        // Optional charging lightning bolt
        float boltLeft = nubRect.right + boltGap;
        if (isCharging) {
            float boltTop = centerY - boltHeight * 0.5f;
            boltPath.reset();
            boltPath.moveTo(boltLeft + boltWidth * 0.62f, boltTop);
            boltPath.lineTo(boltLeft + boltWidth * 0.08f, boltTop + boltHeight * 0.55f);
            boltPath.lineTo(boltLeft + boltWidth * 0.48f, boltTop + boltHeight * 0.55f);
            boltPath.lineTo(boltLeft + boltWidth * 0.36f, boltTop + boltHeight);
            boltPath.lineTo(boltLeft + boltWidth * 0.92f, boltTop + boltHeight * 0.45f);
            boltPath.lineTo(boltLeft + boltWidth * 0.52f, boltTop + boltHeight * 0.45f);
            boltPath.close();
            fillPaint.setColor(accentColor);
            canvas.drawPath(boltPath, fillPaint);
        }

        float textX = (isCharging ? (boltLeft + boltWidth) : nubRect.right) + textGap;
        float textBaseline = centerY - digitCenterY;
        textPaint.setColor(primaryColor);
        canvas.drawText(percentText, textX, textBaseline, textPaint);
    }
}
