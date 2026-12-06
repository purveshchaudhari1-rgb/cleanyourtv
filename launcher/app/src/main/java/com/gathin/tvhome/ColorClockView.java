package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.View;

import java.util.Calendar;

/**
 * Big colourful clock for the screensaver: rounded digits in purple, pink and violet
 * on black, a white dot between hours and minutes, drifting slowly so nothing burns in.
 * Plain Canvas, no images, no network.
 */
public class ColorClockView extends View {

    private static final int[] COLORS = {
            0xFFA98BFF,   // light purple
            0xFFDD68B2,   // pink
            0xFF7048E8,   // violet
            0xFFA033A8    // magenta
    };

    private final Paint digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            invalidate();
            postDelayed(this, 1000);
        }
    };

    public ColorClockView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        digitPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        digitPaint.setTextAlign(Paint.Align.CENTER);
        dotPaint.setColor(0xFFF2F2F2);
        datePaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        datePaint.setTextAlign(Paint.Align.CENTER);
        datePaint.setColor(0x80FFFFFF);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(ticker);
        post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;
        canvas.drawColor(Color.BLACK);

        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        boolean is24 = DateFormat.is24HourFormat(getContext());
        int hour = is24 ? c.get(Calendar.HOUR_OF_DAY) : c.get(Calendar.HOUR);
        if (!is24 && hour == 0) hour = 12;
        int min = c.get(Calendar.MINUTE);
        String[] d = {
                String.valueOf(hour / 10), String.valueOf(hour % 10),
                String.valueOf(min / 10), String.valueOf(min % 10)
        };

        float span = w * 0.88f;
        float cw = span * 0.235f;
        float gap = span * 0.06f;

        digitPaint.setTextSize(100f);
        float zeroWidth = digitPaint.measureText("0");
        float size = 100f * (cw * 1.12f) / zeroWidth;
        size = Math.min(size, h * 0.62f);
        digitPaint.setTextSize(size);
        digitPaint.getTextBounds("0", 0, 1, bounds);
        float digitH = bounds.height();

        // slow drift against burn-in
        float driftX = (float) Math.sin(now / 41000.0 * 2 * Math.PI) * w * 0.03f;
        float driftY = (float) Math.sin(now / 57000.0 * 2 * Math.PI) * h * 0.04f;

        float left = (w - span) / 2f + driftX;
        float cy = h / 2f + driftY;
        float baseline = cy + digitH / 2f;

        float[] cx = {
                left + cw * 0.5f,
                left + cw * 1.5f,
                left + cw * 2f + gap + cw * 0.5f,
                left + cw * 2f + gap + cw * 1.5f
        };
        for (int i = 0; i < 4; i++) {
            digitPaint.setColor(COLORS[i]);
            digitPaint.setAlpha(235);
            canvas.drawText(d[i], cx[i], baseline, digitPaint);
        }

        canvas.drawCircle(left + cw * 2f + gap / 2f, cy, cw * 0.16f, dotPaint);

        datePaint.setTextSize(h * 0.04f);
        CharSequence date = DateFormat.format("EEEE, d MMMM", c);
        canvas.drawText(date.toString(), w / 2f + driftX, baseline + h * 0.09f, datePaint);
    }
}

