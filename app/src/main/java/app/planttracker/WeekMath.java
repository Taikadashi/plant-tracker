package app.planttracker;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Date helpers. Weeks run Sunday through Saturday. */
final class WeekMath {
    private WeekMath() {}

    /** Midnight on the Sunday that starts the week containing {@code day}. */
    static Calendar startOfWeek(Calendar day) {
        Calendar c = (Calendar) day.clone();
        c.set(Calendar.HOUR_OF_DAY, 12); // noon avoids daylight-saving edge cases while stepping days
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        while (c.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) {
            c.add(Calendar.DAY_OF_MONTH, -1);
        }
        return c;
    }

    /** The day {@code offset} days after {@code weekStart} (0 = Sunday ... 6 = Saturday). */
    static Calendar dayOfWeek(Calendar weekStart, int offset) {
        Calendar c = (Calendar) weekStart.clone();
        c.add(Calendar.DAY_OF_MONTH, offset);
        return c;
    }

    /** 0 = Sunday ... 6 = Saturday. */
    static int indexInWeek(Calendar day) {
        return day.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
    }

    /** Storage key like 2026-12-13. Sorts correctly as plain text. */
    static String key(Calendar day) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(day.getTimeZone());
        return f.format(day.getTime());
    }

    /** How many whole weeks {@code weekStart} is before the current week (0 = this week). */
    static int weeksAgo(Calendar weekStart, Calendar today) {
        Calendar thisWeek = startOfWeek(today);
        long diffMs = thisWeek.getTimeInMillis() - startOfWeek(weekStart).getTimeInMillis();
        return (int) Math.round(diffMs / (7.0 * 24 * 60 * 60 * 1000));
    }

    /**
     * Different-plant totals for {@code weeks} consecutive weeks starting at {@code firstWeekStart}.
     * {@code eaten} maps day keys (yyyy-MM-dd) to the plant ids ticked that day.
     */
    static int[] weeklyCounts(java.util.Map<String, Set<Long>> eaten, Calendar firstWeekStart, int weeks) {
        int[] counts = new int[Math.max(0, weeks)];
        for (int w = 0; w < counts.length; w++) {
            Calendar start = dayOfWeek(firstWeekStart, 7 * w);
            Set<Long> all = new HashSet<Long>();
            for (int d = 0; d < 7; d++) {
                Set<Long> s = eaten.get(key(dayOfWeek(start, d)));
                if (s != null) all.addAll(s);
            }
            counts[w] = all.size();
        }
        return counts;
    }

    /** Parses a yyyy-MM-dd key back into a date (noon, local time). */
    static Calendar parseKey(String key) {
        String[] p = key.split("-");
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 12, 0, 0);
        return c;
    }

    /** Number of different plants across all the given day-sets. */
    static int distinctCount(Collection<Set<Long>> days) {
        Set<Long> all = new HashSet<Long>();
        for (Set<Long> s : days) all.addAll(s);
        return all.size();
    }
}
