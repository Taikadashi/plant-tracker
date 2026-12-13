package app.planttracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {

    // Colours
    private static final int GREEN_DARK = 0xFF2E7D32;
    private static final int GREEN = 0xFF43A047;
    private static final int GREEN_LIGHT = 0xFFE8F5E9;
    private static final int BG = 0xFFF5F8F2;
    private static final int TEXT = 0xFF1B2A1C;
    private static final int TEXT_SOFT = 0xFF66756A;
    private static final int TRACK = 0xFFDDE8DA;

    private static final String PREFS = "settings";
    private static final String PREF_GOAL = "weekly_goal";
    private static final int DEFAULT_GOAL = 30;

    private PlantDb db;
    private SharedPreferences prefs;

    // What we're looking at
    private Calendar weekStart;
    private int selectedDay;              // 0 = Sunday ... 6 = Saturday
    private String todayKey;
    private Map<String, Set<Long>> weekEaten;
    private List<PlantDb.Plant> allPlants = new ArrayList<PlantDb.Plant>();
    private final List<PlantDb.Plant> shown = new ArrayList<PlantDb.Plant>();
    private String query = "";
    private boolean showAddRow;

    // Views
    private TextView weekLabel, countText, messageText, dayHeading;
    private Button prevWeek, nextWeek;
    private ProgressBar progress;
    private final LinearLayout[] dayCells = new LinearLayout[7];
    private final TextView[] dayCounts = new TextView[7];
    private EditText search;
    private PlantAdapter adapter;

    // Tabs
    private View logScreen;
    private TrendsScreen trendsScreen;
    private TextView logTab, trendsTab;
    private boolean showingTrends;

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new PlantDb(this);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        getWindow().setStatusBarColor(GREEN_DARK);
        setContentView(buildShell());
        goToToday();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // If the app was left open past midnight, gently move to the new "today".
        if (todayKey != null && !todayKey.equals(WeekMath.key(Calendar.getInstance()))) {
            goToToday();
        }
        if (showingTrends) trendsScreen.refresh(goal());
    }

    @Override
    public void onBackPressed() {
        if (showingTrends) {
            showTab(false); // Back from Trends returns to the log, rather than closing the app
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        db.close();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ tabs

    /** Two screens stacked in one frame, with a tab bar along the bottom. */
    private View buildShell() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        FrameLayout screens = new FrameLayout(this);
        logScreen = buildUi();
        trendsScreen = new TrendsScreen(this, db);
        trendsScreen.setVisibility(View.GONE);
        screens.addView(logScreen);
        screens.addView(trendsScreen);
        shell.addView(screens, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        View divider = new View(this);
        divider.setBackgroundColor(TRACK);
        shell.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        logTab = tabButton("🌱  Log");
        trendsTab = tabButton("📈  Trends");
        logTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab(false); }
        });
        trendsTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab(true); }
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(44), 1);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(44), 1);
        lp2.setMargins(dp(8), 0, 0, 0);
        bar.addView(logTab, lp1);
        bar.addView(trendsTab, lp2);
        shell.addView(bar);
        styleTabs();
        return shell;
    }

    private TextView tabButton(String label) {
        TextView t = text(15, TEXT_SOFT, true);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void showTab(boolean trends) {
        showingTrends = trends;
        hideKeyboard();
        logScreen.setVisibility(trends ? View.GONE : View.VISIBLE);
        trendsScreen.setVisibility(trends ? View.VISIBLE : View.GONE);
        if (trends) {
            trendsScreen.refresh(goal());
        } else {
            reloadAll();
        }
        styleTabs();
    }

    private void styleTabs() {
        logTab.setBackground(showingTrends ? null : rounded(GREEN_LIGHT, dp(22), 0));
        trendsTab.setBackground(showingTrends ? rounded(GREEN_LIGHT, dp(22), 0) : null);
        logTab.setTextColor(showingTrends ? TEXT_SOFT : GREEN_DARK);
        trendsTab.setTextColor(showingTrends ? GREEN_DARK : TEXT_SOFT);
        logTab.setSelected(!showingTrends);
        trendsTab.setSelected(showingTrends);
    }

    // ------------------------------------------------------------------ building the screen

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // ---- Header card: week, count, progress bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(GREEN_DARK);
        header.setPadding(dp(16), dp(12), dp(16), dp(16));

        LinearLayout weekRow = new LinearLayout(this);
        weekRow.setGravity(Gravity.CENTER_VERTICAL);
        prevWeek = arrowButton("‹");
        nextWeek = arrowButton("›");
        weekLabel = text(16, Color.WHITE, true);
        weekLabel.setGravity(Gravity.CENTER);
        weekRow.addView(prevWeek, new LinearLayout.LayoutParams(dp(44), dp(40)));
        weekRow.addView(weekLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        weekRow.addView(nextWeek, new LinearLayout.LayoutParams(dp(44), dp(40)));
        header.addView(weekRow);

        prevWeek.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { changeWeek(-1); }
        });
        nextWeek.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { changeWeek(1); }
        });
        weekLabel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goToToday(); }
        });

        countText = text(28, Color.WHITE, true);
        countText.setGravity(Gravity.CENTER);
        countText.setPadding(0, dp(4), 0, dp(8));
        countText.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showGoalDialog(); }
        });
        header.addView(countText);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressDrawable(progressDrawable());
        header.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));

        messageText = text(14, 0xFFDCEFD9, false);
        messageText.setGravity(Gravity.CENTER);
        messageText.setPadding(0, dp(8), 0, 0);
        header.addView(messageText);
        root.addView(header);

        // ---- Day picker: S M T W T F S
        LinearLayout days = new LinearLayout(this);
        days.setPadding(dp(8), dp(10), dp(8), dp(4));
        String[] letters = {"S", "M", "T", "W", "T", "F", "S"};
        for (int i = 0; i < 7; i++) {
            final int index = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, dp(6), 0, dp(6));
            TextView letter = text(12, TEXT_SOFT, true);
            letter.setText(letters[i]);
            letter.setGravity(Gravity.CENTER);
            TextView number = text(17, TEXT, true);
            number.setGravity(Gravity.CENTER);
            TextView count = text(11, TEXT_SOFT, false);
            count.setGravity(Gravity.CENTER);
            cell.addView(letter);
            cell.addView(number);
            cell.addView(count);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectDay(index); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            days.addView(cell, lp);
            dayCells[i] = cell;
            dayCounts[i] = count;
        }
        root.addView(days);

        dayHeading = text(15, TEXT, true);
        dayHeading.setPadding(dp(16), dp(6), dp(16), dp(2));
        root.addView(dayHeading);
        TextView hint = text(12, TEXT_SOFT, false);
        hint.setText("Tap a plant to tick it off. Everything saves automatically.");
        hint.setPadding(dp(16), 0, dp(16), dp(6));
        root.addView(hint);

        // ---- Search + add button
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(12), dp(2), dp(12), dp(6));
        search = new EditText(this);
        search.setHint("Search plants…");
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        search.setBackground(rounded(Color.WHITE, dp(24), TRACK));
        search.setPadding(dp(16), dp(10), dp(16), dp(10));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                rebuildList();
            }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                hideKeyboard();
                return true;
            }
        });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Button add = new Button(this);
        add.setText("+");
        add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        add.setTextColor(Color.WHITE);
        add.setBackground(rounded(GREEN, dp(24), 0));
        add.setPadding(0, 0, 0, 0);
        add.setContentDescription("Add a new plant");
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddDialog(query); }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        addLp.setMargins(dp(8), 0, 0, 0);
        searchRow.addView(add, addLp);
        root.addView(searchRow);

        // ---- The plant list
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setClipToPadding(false);
        list.setPadding(dp(12), 0, dp(12), dp(24));
        adapter = new PlantAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Object item = adapter.getItem(position);
                if (item instanceof PlantDb.Plant) {
                    togglePlant((PlantDb.Plant) item);
                } else {
                    showAddDialog(query);
                }
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                Object item = adapter.getItem(position);
                if (item instanceof PlantDb.Plant && ((PlantDb.Plant) item).custom) {
                    confirmDelete((PlantDb.Plant) item);
                    return true;
                }
                return false;
            }
        });
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int state) {
                if (state == SCROLL_STATE_TOUCH_SCROLL) hideKeyboard();
            }
            @Override public void onScroll(android.widget.AbsListView v, int a, int b, int c) {}
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        return root;
    }

    // ------------------------------------------------------------------ navigation

    private void goToToday() {
        Calendar today = Calendar.getInstance();
        todayKey = WeekMath.key(today);
        weekStart = WeekMath.startOfWeek(today);
        selectedDay = WeekMath.indexInWeek(today);
        reloadAll();
    }

    private void changeWeek(int delta) {
        Calendar candidate = (Calendar) weekStart.clone();
        candidate.add(Calendar.DAY_OF_MONTH, 7 * delta);
        if (WeekMath.weeksAgo(candidate, Calendar.getInstance()) < 0) return; // no future weeks
        weekStart = candidate;
        // Keep the same weekday, but never land on a day that hasn't happened yet.
        while (selectedDay > 0 && isFuture(selectedDay)) selectedDay--;
        reloadAll();
    }

    private void selectDay(int index) {
        if (isFuture(index)) {
            Toast.makeText(this, "That day hasn't happened yet 🌱", Toast.LENGTH_SHORT).show();
            return;
        }
        selectedDay = index;
        updateHeaderAndDays();
        adapter.notifyDataSetChanged();
    }

    private boolean isFuture(int index) {
        return WeekMath.key(WeekMath.dayOfWeek(weekStart, index)).compareTo(todayKey) > 0;
    }

    private String selectedKey() {
        return WeekMath.key(WeekMath.dayOfWeek(weekStart, selectedDay));
    }

    // ------------------------------------------------------------------ data

    private void reloadAll() {
        allPlants = db.getAllPlants();
        weekEaten = db.getEatenBetween(
                WeekMath.key(weekStart), WeekMath.key(WeekMath.dayOfWeek(weekStart, 6)));
        updateHeaderAndDays();
        rebuildList();
    }

    /** Filters by the search text and sorts: most recently used first, then A–Z. */
    private void rebuildList() {
        String q = query.toLowerCase(Locale.getDefault());
        shown.clear();
        boolean exactMatch = false;
        for (PlantDb.Plant p : allPlants) {
            String name = p.name.toLowerCase(Locale.getDefault());
            if (name.equals(q)) exactMatch = true;
            if (q.isEmpty() || name.contains(q)
                    || p.category.toLowerCase(Locale.getDefault()).contains(q)) {
                shown.add(p);
            }
        }
        Collections.sort(shown, new Comparator<PlantDb.Plant>() {
            @Override public int compare(PlantDb.Plant a, PlantDb.Plant b) {
                if (a.lastUsed != b.lastUsed) return a.lastUsed > b.lastUsed ? -1 : 1;
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        showAddRow = !q.isEmpty() && !exactMatch;
        adapter.notifyDataSetChanged();
    }

    private Set<Long> eatenOn(String dayKey) {
        Set<Long> s = weekEaten.get(dayKey);
        if (s == null) {
            s = new HashSet<Long>();
            weekEaten.put(dayKey, s);
        }
        return s;
    }

    private boolean eatenElsewhereThisWeek(long plantId, String exceptDay) {
        for (Map.Entry<String, Set<Long>> e : weekEaten.entrySet()) {
            if (!e.getKey().equals(exceptDay) && e.getValue().contains(plantId)) return true;
        }
        return false;
    }

    private void togglePlant(PlantDb.Plant p) {
        String day = selectedKey();
        Set<Long> set = eatenOn(day);
        boolean nowEaten = !set.contains(p.id);
        long used = db.setEaten(day, p.id, nowEaten, System.currentTimeMillis());
        if (nowEaten) {
            set.add(p.id);
            p.lastUsed = used;
        } else {
            set.remove(p.id);
        }
        // Note: we deliberately don't re-sort here, so rows don't jump around under your finger.
        // The list re-sorts by "recent" next time you search, switch weeks, or reopen the app.
        int before = countText.getTag() == null ? 0 : (Integer) countText.getTag();
        updateHeaderAndDays();
        int after = (Integer) countText.getTag();
        int goal = goal();
        if (before < goal && after >= goal) {
            Toast.makeText(this, "🎉 You reached " + goal + " plants this week! Amazing!", Toast.LENGTH_LONG).show();
        }
        adapter.notifyDataSetChanged();
    }

    private int goal() {
        return Math.max(1, prefs.getInt(PREF_GOAL, DEFAULT_GOAL));
    }

    // ------------------------------------------------------------------ header + day picker

    private void updateHeaderAndDays() {
        Calendar now = Calendar.getInstance();
        int ago = WeekMath.weeksAgo(weekStart, now);
        SimpleDateFormat md = new SimpleDateFormat("MMM d", Locale.getDefault());
        String range = md.format(weekStart.getTime()) + " – "
                + md.format(WeekMath.dayOfWeek(weekStart, 6).getTime());
        String which = ago == 0 ? "This week" : ago == 1 ? "Last week" : ago + " weeks ago";
        weekLabel.setText(which + "  ·  " + range);
        nextWeek.setEnabled(ago > 0);
        nextWeek.setAlpha(ago > 0 ? 1f : 0.3f);

        int count = WeekMath.distinctCount(weekEaten.values());
        int goal = goal();
        countText.setTag(count);
        countText.setText(count + " / " + goal + " plants");
        progress.setMax(goal);
        progress.setProgress(Math.min(count, goal));
        messageText.setText(encouragement(count, goal));

        SimpleDateFormat dayNum = new SimpleDateFormat("d", Locale.getDefault());
        for (int i = 0; i < 7; i++) {
            Calendar d = WeekMath.dayOfWeek(weekStart, i);
            String key = WeekMath.key(d);
            LinearLayout cell = dayCells[i];
            ((TextView) cell.getChildAt(1)).setText(dayNum.format(d.getTime()));
            Set<Long> s = weekEaten.get(key);
            int n = s == null ? 0 : s.size();
            dayCounts[i].setText(n == 0 ? "·" : String.valueOf(n));

            boolean selected = i == selectedDay;
            boolean isToday = key.equals(todayKey);
            boolean future = key.compareTo(todayKey) > 0;
            cell.setBackground(selected ? rounded(GREEN, dp(14), 0)
                    : isToday ? rounded(GREEN_LIGHT, dp(14), GREEN) : null);
            int c1 = selected ? Color.WHITE : TEXT;
            int c2 = selected ? 0xFFE0F2E0 : TEXT_SOFT;
            ((TextView) cell.getChildAt(0)).setTextColor(c2);
            ((TextView) cell.getChildAt(1)).setTextColor(c1);
            dayCounts[i].setTextColor(c2);
            cell.setAlpha(future ? 0.35f : 1f);
        }

        SimpleDateFormat full = new SimpleDateFormat("EEEE, MMM d", Locale.getDefault());
        String dayName = full.format(WeekMath.dayOfWeek(weekStart, selectedDay).getTime());
        dayHeading.setText((selectedKey().equals(todayKey) ? "Today · " : "") + dayName);
    }

    private static String encouragement(int count, int goal) {
        if (count == 0) return "Every plant counts. Let's begin! 🌱";
        if (count >= goal) return "Goal reached! What a wonderfully colourful week 🎉";
        int left = goal - count;
        if (count * 2 < goal) return "Lovely start! " + left + " more to go 🌿";
        return "You're more than halfway! Just " + left + " more 🌻";
    }

    // ------------------------------------------------------------------ dialogs

    private void showAddDialog(String prefill) {
        final EditText input = new EditText(this);
        input.setHint("e.g. Dragon fruit");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setText(capitalize(prefill));
        input.setSelection(input.getText().length());
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(input);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Add a new plant")
                .setMessage("It will be saved to your list and ticked for " + shortDay() + ".")
                .setView(box)
                .setPositiveButton("Add", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                input.requestFocus();
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String name = capitalize(input.getText().toString().trim());
                        if (name.isEmpty()) {
                            input.setError("Please type a name");
                            return;
                        }
                        long id = db.addCustomPlant(name);
                        if (id == -1) {
                            input.setError("You already have “" + name + "” in your list");
                            return;
                        }
                        dialog.dismiss();
                        allPlants = db.getAllPlants();
                        PlantDb.Plant added = null;
                        for (PlantDb.Plant p : allPlants) if (p.id == id) added = p;
                        if (added != null) togglePlant(added);
                        search.setText(""); // clear the search...
                        query = "";
                        rebuildList();      // ...and re-sort, so the new plant sits at the top
                        hideKeyboard();
                        Toast.makeText(MainActivity.this, "Added " + name + " 🌱", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        dialog.getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
    }

    private void confirmDelete(final PlantDb.Plant p) {
        new AlertDialog.Builder(this)
                .setTitle("Remove “" + p.name + "”?")
                .setMessage("This removes your custom plant and any days it was ticked.")
                .setPositiveButton("Remove", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        db.deletePlant(p.id);
                        reloadAll();
                    }
                })
                .setNegativeButton("Keep it", null)
                .show();
    }

    private void showGoalDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(goal()));
        input.setSelection(input.getText().length());
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Weekly goal")
                .setMessage("How many different plants would you like to eat each week? "
                        + "Many people aim for 30.")
                .setView(box)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        try {
                            int g = Integer.parseInt(input.getText().toString().trim());
                            if (g > 0 && g <= 500) {
                                prefs.edit().putInt(PREF_GOAL, g).apply();
                                updateHeaderAndDays();
                            }
                        } catch (NumberFormatException ignored) {
                            // keep the old goal
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String shortDay() {
        if (selectedKey().equals(todayKey)) return "today";
        return new SimpleDateFormat("EEEE", Locale.getDefault())
                .format(WeekMath.dayOfWeek(weekStart, selectedDay).getTime());
    }

    // ------------------------------------------------------------------ list adapter

    private final class PlantAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size() + (showAddRow ? 1 : 0); }

        @Override public Object getItem(int position) {
            if (showAddRow) {
                if (position == 0) return "add";
                return shown.get(position - 1);
            }
            return shown.get(position);
        }

        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int position) {
            return getItem(position) instanceof PlantDb.Plant ? 0 : 1;
        }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Object item = getItem(position);
            if (!(item instanceof PlantDb.Plant)) {
                TextView tv = convertView instanceof TextView ? (TextView) convertView : addRowView();
                tv.setText("+  Add “" + capitalize(query) + "” as a new plant");
                return tv;
            }
            PlantDb.Plant p = (PlantDb.Plant) item;
            Row row = convertView != null && convertView.getTag() instanceof Row
                    ? (Row) convertView.getTag() : new Row();
            String day = selectedKey();
            boolean today = eatenOn(day).contains(p.id);
            boolean week = eatenElsewhereThisWeek(p.id, day);
            row.check.setChecked(today);
            row.name.setText(p.name);
            String sub = p.category;
            if (week && !today) sub += "  ·  ✓ already counted this week";
            if (p.custom) sub += "  ·  hold to remove";
            row.sub.setText(sub);
            row.sub.setTextColor(week && !today ? GREEN : TEXT_SOFT);
            row.root.setBackground(rounded(today ? GREEN_LIGHT : Color.WHITE, dp(12),
                    today ? GREEN : 0));
            return row.container;
        }
    }

    private final class Row {
        final LinearLayout container, root;
        final CheckBox check;
        final TextView name, sub;

        Row() {
            container = new LinearLayout(MainActivity.this);
            container.setPadding(0, dp(3), 0, dp(3));
            root = new LinearLayout(MainActivity.this);
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(dp(8), dp(8), dp(12), dp(8));
            check = new CheckBox(MainActivity.this);
            check.setClickable(false);
            check.setFocusable(false);
            check.setButtonTintList(android.content.res.ColorStateList.valueOf(GREEN));
            LinearLayout texts = new LinearLayout(MainActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            name = text(16, TEXT, true);
            sub = text(12, TEXT_SOFT, false);
            texts.addView(name);
            texts.addView(sub);
            root.addView(check);
            root.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            container.addView(root, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            container.setTag(this);
            container.setLayoutParams(new android.widget.AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private TextView addRowView() {
        TextView tv = text(16, GREEN_DARK, true);
        tv.setPadding(dp(16), dp(16), dp(16), dp(16));
        tv.setBackground(rounded(GREEN_LIGHT, dp(12), GREEN));
        return tv;
    }

    // ------------------------------------------------------------------ small helpers

    private TextView text(int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button arrowButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        b.setTextColor(Color.WHITE);
        b.setBackground(null);
        b.setPadding(0, 0, 0, 0);
        b.setContentDescription(label.equals("‹") ? "Previous week" : "Next week");
        return b;
    }

    private GradientDrawable rounded(int fill, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private Drawable progressDrawable() {
        GradientDrawable track = rounded(0x40FFFFFF, dp(7), 0);
        GradientDrawable fill = rounded(0xFFA5D6A7, dp(7), 0);
        ClipDrawable clip = new ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{track, clip});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        return layers;
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
