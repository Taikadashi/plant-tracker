package app.planttracker;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The "Trends" tab: summary tiles, a weekly bar chart and a week-by-week list. */
final class TrendsScreen extends ScrollView {

    private static final int GREEN_DARK = 0xFF2E7D32;
    private static final int GREEN = 0xFF43A047;
    private static final int GREEN_LIGHT = 0xFFE8F5E9;
    private static final int BG = 0xFFF5F8F2;
    private static final int TEXT = 0xFF1B2A1C;
    private static final int TEXT_SOFT = 0xFF66756A;
    private static final int BORDER = 0xFFDDE8DA;

    private static final int[] RANGES = {12, 26, 52};
    private static final String[] RANGE_LABELS = {"12 weeks", "6 months", "1 year"};

    private final PlantDb db;
    private int rangeIndex = 0;
    private int goal = 30;

    private final TextView[] rangeButtons = new TextView[RANGES.length];
    private final TextView[] tileValues = new TextView[4];
    private final WeeklyChart chart;
    private final TextView caption;
    private final TextView chartHint;
    private final LinearLayout weekList;
    private final LinearLayout content;
    private final TextView emptyState;

    private int[] counts = new int[0];
    private Calendar firstWeek;
    private int thisWeekIndex = -1;

    TrendsScreen(Context context, PlantDb db) {
        super(context);
        this.db = db;
        setBackgroundColor(BG);
        setFillViewport(true);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(GREEN_DARK);
        header.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView title = text(22, Color.WHITE, true);
        title.setText("Your plant trends");
        TextView subtitle = text(14, 0xFFDCEFD9, false);
        subtitle.setText("Different plants you ate each week (Sunday – Saturday)");
        header.addView(title);
        header.addView(subtitle);

        LinearLayout ranges = new LinearLayout(context);
        ranges.setPadding(0, dp(12), 0, 0);
        for (int i = 0; i < RANGES.length; i++) {
            final int index = i;
            TextView b = text(13, Color.WHITE, true);
            b.setText(RANGE_LABELS[i]);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(12), dp(7), dp(12), dp(7));
            b.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    rangeIndex = index;
                    refresh(goal);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(i == 0 ? 0 : dp(6), 0, 0, 0);
            ranges.addView(b, lp);
            rangeButtons[i] = b;
        }
        header.addView(ranges);
        root.addView(header);

        // ---- Empty state (before anything has been logged)
        emptyState = text(16, TEXT_SOFT, false);
        emptyState.setGravity(Gravity.CENTER);
        emptyState.setPadding(dp(32), dp(48), dp(32), dp(48));
        emptyState.setText("Your chart will grow here 🌱\n\nTick a few plants on the Log tab and come back to see your weeks add up.");
        root.addView(emptyState);

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(24));
        root.addView(content);

        // ---- Summary tiles
        LinearLayout tiles = new LinearLayout(context);
        String[] tileLabels = {"This week", "Weekly avg", "Best week", "Goal weeks"};
        for (int i = 0; i < 4; i++) {
            LinearLayout tile = new LinearLayout(context);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(4), dp(10), dp(4), dp(10));
            tile.setBackground(card());
            TextView value = text(22, TEXT, true);
            value.setGravity(Gravity.CENTER);
            TextView label = text(11, TEXT_SOFT, false);
            label.setGravity(Gravity.CENTER);
            label.setText(tileLabels[i]);
            tile.addView(value);
            tile.addView(label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(i == 0 ? 0 : dp(6), 0, 0, 0);
            tiles.addView(tile, lp);
            tileValues[i] = value;
        }
        content.addView(tiles);

        // ---- Chart card
        LinearLayout chartCard = new LinearLayout(context);
        chartCard.setOrientation(LinearLayout.VERTICAL);
        chartCard.setBackground(card());
        chartCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        TextView chartTitle = text(15, TEXT, true);
        chartTitle.setText("Plants per week");
        chartHint = text(12, TEXT_SOFT, false);
        chartHint.setText("Tap or slide across the bars to see each week.");
        chartHint.setPadding(0, 0, 0, dp(8));
        chartCard.addView(chartTitle);
        chartCard.addView(chartHint);
        chart = new WeeklyChart(context);
        chart.setOnWeekSelected(new WeeklyChart.OnWeekSelected() {
            @Override public void onWeekSelected(int index) { updateCaption(index); }
        });
        chartCard.addView(chart, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        caption = text(14, TEXT, false);
        caption.setPadding(dp(4), dp(10), dp(4), 0);
        chartCard.addView(caption);
        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chartLp.setMargins(0, dp(10), 0, 0);
        content.addView(chartCard, chartLp);

        // ---- Week-by-week list
        TextView listTitle = text(15, TEXT, true);
        listTitle.setText("Week by week");
        listTitle.setPadding(dp(4), dp(18), 0, dp(6));
        content.addView(listTitle);
        weekList = new LinearLayout(context);
        weekList.setOrientation(LinearLayout.VERTICAL);
        weekList.setBackground(card());
        weekList.setClipToOutline(true); // keeps highlighted rows inside the rounded corners
        content.addView(weekList);
    }

    /** Reloads everything from the database. Call whenever the tab is shown. */
    void refresh(int goal) {
        this.goal = goal;
        for (int i = 0; i < rangeButtons.length; i++) {
            boolean on = i == rangeIndex;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(16));
            g.setColor(on ? Color.WHITE : 0x00000000);
            g.setStroke(dp(1), on ? Color.WHITE : 0x80FFFFFF);
            rangeButtons[i].setBackground(g);
            rangeButtons[i].setTextColor(on ? GREEN_DARK : Color.WHITE);
        }

        String firstDay = db.getFirstDay();
        boolean empty = firstDay == null;
        emptyState.setVisibility(empty ? VISIBLE : GONE);
        content.setVisibility(empty ? GONE : VISIBLE);
        if (empty) return;

        Calendar today = Calendar.getInstance();
        Calendar thisWeek = WeekMath.startOfWeek(today);
        int weeksSinceStart = WeekMath.weeksAgo(WeekMath.startOfWeek(WeekMath.parseKey(firstDay)), today);
        int weeks = Math.max(1, Math.min(RANGES[rangeIndex], weeksSinceStart + 1));
        firstWeek = WeekMath.dayOfWeek(thisWeek, -7 * (weeks - 1));
        Map<String, Set<Long>> eaten = db.getEatenBetween(
                WeekMath.key(firstWeek), WeekMath.key(WeekMath.dayOfWeek(thisWeek, 6)));
        counts = WeekMath.weeklyCounts(eaten, firstWeek, weeks);
        thisWeekIndex = weeks - 1;

        // Tiles. The average uses finished weeks only, so a half-done week doesn't drag it down.
        int best = 0, goalWeeks = 0, sum = 0;
        for (int c : counts) {
            best = Math.max(best, c);
            if (c >= goal) goalWeeks++;
        }
        for (int i = 0; i < thisWeekIndex; i++) sum += counts[i];
        tileValues[0].setText(String.valueOf(counts[thisWeekIndex]));
        tileValues[1].setText(thisWeekIndex == 0 ? "–"
                : String.valueOf(Math.round(sum / (float) thisWeekIndex)));
        tileValues[2].setText(String.valueOf(best));
        tileValues[3].setText(String.valueOf(goalWeeks));

        chartHint.setText("- - -  dashed line = your goal of " + goal
                + "\nTap or slide across the bars to see each week.");
        chart.setData(counts, firstWeek, goal, thisWeekIndex);
        updateCaption(thisWeekIndex);
        buildWeekList();
    }

    private void updateCaption(int index) {
        if (index < 0 || index >= counts.length) return;
        int c = counts[index];
        String text = rangeText(index) + (index == thisWeekIndex ? " (this week so far)" : "")
                + ":  " + c + (c == 1 ? " plant" : " plants");
        if (c >= goal) text += "  ✓ goal reached";
        else if (index == thisWeekIndex) text += "  ·  " + (goal - c) + " to go";
        caption.setText(text);
    }

    private void buildWeekList() {
        weekList.removeAllViews();
        for (int i = counts.length - 1; i >= 0; i--) {
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(11), dp(14), dp(11));
            TextView range = text(14, TEXT, i == thisWeekIndex);
            range.setText(rangeText(i) + (i == thisWeekIndex ? "  (this week)" : ""));
            TextView value = text(14, TEXT, true);
            value.setText(counts[i] + (counts[i] >= goal ? "  ✓" : ""));
            row.addView(range, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(value);
            if (counts[i] >= goal) row.setBackgroundColor(GREEN_LIGHT);
            weekList.addView(row);
            if (i > 0) {
                View divider = new View(getContext());
                divider.setBackgroundColor(BORDER);
                weekList.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
            }
        }
    }

    private String rangeText(int index) {
        SimpleDateFormat md = new SimpleDateFormat("MMM d", Locale.getDefault());
        Calendar start = WeekMath.dayOfWeek(firstWeek, 7 * index);
        return md.format(start.getTime()) + " – " + md.format(WeekMath.dayOfWeek(start, 6).getTime());
    }

    private GradientDrawable card() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), BORDER);
        return g;
    }

    private TextView text(int sp, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
