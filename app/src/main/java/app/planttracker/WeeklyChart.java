package app.planttracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * A simple bar chart: one bar per week, a dashed goal line, and the tapped week highlighted.
 * Bars have rounded tops sitting on a common baseline; the grid and axis labels stay quiet
 * so the bars do the talking.
 */
final class WeeklyChart extends View {

    interface OnWeekSelected { void onWeekSelected(int index); }

    private static final int BAR = 0xFF43A047;
    private static final int BAR_SELECTED = 0xFF1B5E20;
    private static final int GRID = 0xFFE3EBE0;
    private static final int AXIS_TEXT = 0xFF66756A;
    private static final int GOAL = 0xFF5D6B60;
    private static final int TEXT = 0xFF1B2A1C;

    private int[] counts = new int[0];
    private Calendar firstWeek;
    private int goal = 30;
    private int selected = -1;
    private OnWeekSelected listener;

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valueText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float density;

    // Plot area, computed in onDraw and reused for touch handling.
    private float plotLeft, plotRight, slot;

    WeeklyChart(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        float sp = getResources().getDisplayMetrics().scaledDensity;
        gridPaint.setColor(GRID);
        gridPaint.setStrokeWidth(dp(1));
        goalPaint.setColor(GOAL);
        goalPaint.setStyle(Paint.Style.STROKE);
        goalPaint.setStrokeWidth(dp(1.5f));
        goalPaint.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(4)}, 0));
        axisText.setColor(AXIS_TEXT);
        axisText.setTextSize(11 * sp);
        valueText.setColor(TEXT);
        valueText.setTextSize(13 * sp);
        valueText.setTypeface(Typeface.DEFAULT_BOLD);
        valueText.setTextAlign(Paint.Align.CENTER);
        setContentDescription("Bar chart of different plants eaten each week");
    }

    void setData(int[] counts, Calendar firstWeek, int goal, int selected) {
        this.counts = counts;
        this.firstWeek = firstWeek;
        this.goal = goal;
        this.selected = selected;
        invalidate();
    }

    void setOnWeekSelected(OnWeekSelected l) { listener = l; }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(dp(240)));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int n = counts.length;
        if (n == 0 || firstWeek == null) return;

        float top = dp(26);                     // room for the value label above the tallest bar
        float bottom = getHeight() - dp(24);    // room for date labels
        int max = goal;
        for (int c : counts) max = Math.max(max, c);
        int step = niceStep(max);
        int yMax = Math.max(step, ((max + step - 1) / step) * step);

        // Y axis labels + quiet grid lines
        float labelWidth = axisText.measureText(String.valueOf(yMax)) + dp(8);
        plotLeft = labelWidth;
        plotRight = getWidth() - dp(4);
        for (int v = 0; v <= yMax; v += step) {
            float y = yFor(v, yMax, top, bottom);
            canvas.drawLine(plotLeft, y, plotRight, y, gridPaint);
            canvas.drawText(String.valueOf(v), 0, y + dp(4), axisText);
        }

        // Bars
        slot = (plotRight - plotLeft) / n;
        float gap = Math.max(dp(2), slot * 0.25f);
        float barWidth = Math.min(dp(28), slot - gap);
        float radius = Math.min(dp(4), barWidth / 2);
        for (int i = 0; i < n; i++) {
            if (counts[i] == 0) continue;
            float cx = plotLeft + slot * (i + 0.5f);
            float yTop = yFor(counts[i], yMax, top, bottom);
            rect.set(cx - barWidth / 2, yTop, cx + barWidth / 2, bottom);
            path.reset();
            path.addRoundRect(rect, new float[]{radius, radius, radius, radius, 0, 0, 0, 0}, Path.Direction.CW);
            barPaint.setColor(i == selected ? BAR_SELECTED : BAR);
            canvas.drawPath(path, barPaint);
        }

        // Baseline
        canvas.drawLine(plotLeft, bottom, plotRight, bottom, gridPaint);

        // Goal line (drawn over bars so it stays visible). Its label lives in the card's
        // subtitle, so it can never sit on top of a bar.
        float gy = yFor(goal, yMax, top, bottom);
        path.reset();
        path.moveTo(plotLeft, gy);
        path.lineTo(plotRight, gy);
        canvas.drawPath(path, goalPaint);

        // Value label on the selected bar only
        if (selected >= 0 && selected < n) {
            float cx = plotLeft + slot * (selected + 0.5f);
            float y = yFor(counts[selected], yMax, top, bottom) - dp(6);
            String label = String.valueOf(counts[selected]);
            float half = valueText.measureText(label) / 2;
            cx = Math.max(half, Math.min(cx, getWidth() - half)); // keep it on screen at the edges
            canvas.drawText(label, cx, y, valueText);
        }

        // Date labels: at most ~6 across, anchored on the newest week, and any label that
        // would touch its neighbour is skipped so they never collide.
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d", Locale.getDefault());
        int every = Math.max(1, (int) Math.ceil(n / 6.0));
        float nextRightEdge = getWidth() + dp(8); // the newest label always fits
        for (int i = n - 1; i >= 0; i -= every) {
            String label = fmt.format(WeekMath.dayOfWeek(firstWeek, 7 * i).getTime());
            float w = axisText.measureText(label);
            float cx = plotLeft + slot * (i + 0.5f);
            float x = Math.max(0, Math.min(cx - w / 2, getWidth() - w));
            if (x + w + dp(8) > nextRightEdge) continue;
            canvas.drawText(label, x, getHeight() - dp(6), axisText);
            nextRightEdge = x;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (counts.length == 0 || slot <= 0) return false;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (action == MotionEvent.ACTION_DOWN && getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            int i = (int) ((e.getX() - plotLeft) / slot);
            i = Math.max(0, Math.min(counts.length - 1, i));
            if (i != selected) {
                selected = i;
                invalidate();
                if (listener != null) listener.onWeekSelected(i);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) performClick();
        return action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private static float yFor(int v, int yMax, float top, float bottom) {
        return bottom - (bottom - top) * v / (float) yMax;
    }

    /** A friendly grid step (1, 2, 5, 10, 20, 25, 50...) giving about 4 lines. */
    static int niceStep(int max) {
        int[] steps = {1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500};
        for (int s : steps) if (max / s <= 5) return s;
        return 1000;
    }

    private float dp(float v) { return v * density; }
}
