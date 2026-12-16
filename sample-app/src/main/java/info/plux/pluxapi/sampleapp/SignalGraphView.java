package info.plux.pluxapi.sampleapp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

/**
 * Live scrolling strip charts, one per analog channel (A1..A6), stacked as small
 * multiples that share a time axis. Each strip auto-scales to the samples it is
 * currently showing, so small signals (and the 6-bit A5/A6 of the original BITalino)
 * stay visible. The visible range is printed at the right of each strip.
 */
public class SignalGraphView extends View {

    private static final int CHANNELS = 6;
    /** Minimum vertical span, in ADC units, so flat noise is not blown up to full height. */
    private static final int MIN_SPAN = 16;

    private static final int COLOR_LINE = 0xFF257DE0;
    private static final int COLOR_GRID = 0xFFE6E6E6;
    private static final int COLOR_TEXT_PRIMARY = 0xFF191919;
    private static final int COLOR_TEXT_SECONDARY = 0xFF666666;

    private int capacity = 500; // 5 s at 100 Hz
    private final int[][] samples = new int[CHANNELS][];
    private int count = 0;   // samples stored (<= capacity)
    private int head = 0;    // index where the next sample is written

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint();
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rangePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private final float gap;
    private final float pad;

    public SignalGraphView(Context context) {
        this(context, null);
    }

    public SignalGraphView(Context context, AttributeSet attrs) {
        super(context, attrs);
        for (int c = 0; c < CHANNELS; c++) samples[c] = new int[capacity];

        linePaint.setColor(COLOR_LINE);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(2));
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        gridPaint.setColor(COLOR_GRID);
        gridPaint.setStrokeWidth(dp(1));

        labelPaint.setColor(COLOR_TEXT_PRIMARY);
        labelPaint.setTextSize(sp(13));
        labelPaint.setFakeBoldText(true);

        valuePaint.setColor(COLOR_TEXT_PRIMARY);
        valuePaint.setTextSize(sp(13));

        rangePaint.setColor(COLOR_TEXT_SECONDARY);
        rangePaint.setTextSize(sp(11));
        rangePaint.setTextAlign(Paint.Align.RIGHT);

        gap = dp(6);
        pad = dp(8);
        setContentDescription("Live signal graph for analog channels A1 to A6");
    }

    /** Sets how many samples are shown across the width (e.g. seconds x sample rate). */
    public void setCapacity(int newCapacity) {
        capacity = Math.max(2, newCapacity);
        for (int c = 0; c < CHANNELS; c++) samples[c] = new int[capacity];
        clear();
    }

    public void clear() {
        count = 0;
        head = 0;
        invalidate();
    }

    /** Appends one frame's analog values. Call on the UI thread. */
    public void addSample(int[] analog) {
        if (analog == null) return;
        for (int c = 0; c < CHANNELS; c++) {
            samples[c][head] = c < analog.length ? analog[c] : 0;
        }
        head = (head + 1) % capacity;
        if (count < capacity) count++;
        invalidate(); // coalesced by the framework to one redraw per display frame
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth() - getPaddingLeft() - getPaddingRight();
        float height = getHeight() - getPaddingTop() - getPaddingBottom();
        float left = getPaddingLeft();
        float stripH = (height - gap * (CHANNELS - 1)) / CHANNELS;
        float textH = labelPaint.getTextSize();

        for (int c = 0; c < CHANNELS; c++) {
            float top = getPaddingTop() + c * (stripH + gap);
            float plotTop = top + textH + dp(2);
            float plotBottom = top + stripH - dp(2);

            // Recessive grid: top, middle and bottom of the strip's current range.
            float mid = (plotTop + plotBottom) / 2f;
            canvas.drawLine(left, plotTop, left + width, plotTop, gridPaint);
            canvas.drawLine(left, mid, left + width, mid, gridPaint);
            canvas.drawLine(left, plotBottom, left + width, plotBottom, gridPaint);

            // Strip title (names the single series, so no legend needed).
            canvas.drawText("A" + (c + 1), left + pad, top + textH - dp(1), labelPaint);

            if (count == 0) continue;

            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (int i = 0; i < count; i++) {
                int v = samples[c][index(i)];
                if (v < min) min = v;
                if (v > max) max = v;
            }
            if (max - min < MIN_SPAN) {
                int centre = (max + min) / 2;
                min = centre - MIN_SPAN / 2;
                max = min + MIN_SPAN;
            }
            float span = max - min;

            int latest = samples[c][index(count - 1)];
            float labelW = labelPaint.measureText("A" + (c + 1));
            canvas.drawText(String.valueOf(latest), left + pad + labelW + dp(8), top + textH - dp(1), valuePaint);
            canvas.drawText(min + " – " + max, left + width - pad, top + textH - dp(1), rangePaint);

            // Newest sample at the right edge; the trace scrolls left as data arrives.
            float step = width / (capacity - 1);
            float startX = left + width - step * (count - 1);
            path.reset();
            for (int i = 0; i < count; i++) {
                float x = startX + i * step;
                float y = plotBottom - (samples[c][index(i)] - min) / span * (plotBottom - plotTop);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            canvas.drawPath(path, linePaint);
        }

        if (count == 0) {
            Paint hint = rangePaint;
            Paint.Align old = hint.getTextAlign();
            hint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Press Start to see live signals", left + width / 2f,
                    getPaddingTop() + height / 2f, hint);
            hint.setTextAlign(old);
        }
    }

    /** Maps the i-th oldest stored sample to its ring-buffer slot. */
    private int index(int i) {
        int oldest = (head - count + capacity) % capacity;
        return (oldest + i) % capacity;
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
}
