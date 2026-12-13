package app.planttracker;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stores everything on the phone in a small SQLite database.
 *  - plants:  every plant you can pick (starter list + your own custom ones)
 *  - eaten:   one row per (day, plant) you ticked
 */
final class PlantDb extends SQLiteOpenHelper {

    static final class Plant {
        long id;
        String name;
        String category;
        boolean custom;
        long lastUsed; // when you last ticked it (milliseconds), 0 = never; used for "recents" sorting
    }

    PlantDb(Context context) {
        super(context, "plants.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE plants (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL UNIQUE COLLATE NOCASE, " +
                "category TEXT NOT NULL, " +
                "custom INTEGER NOT NULL DEFAULT 0, " +
                "last_used INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE eaten (" +
                "day TEXT NOT NULL, " +          // yyyy-MM-dd
                "plant_id INTEGER NOT NULL, " +
                "PRIMARY KEY (day, plant_id))");
        db.execSQL("CREATE INDEX eaten_plant ON eaten(plant_id)");

        db.beginTransaction();
        try {
            for (String[] group : DefaultPlants.GROUPS) {
                for (int i = 1; i < group.length; i++) {
                    ContentValues v = new ContentValues();
                    v.put("name", group[i]);
                    v.put("category", group[0]);
                    db.insert("plants", null, v);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Only one version so far.
    }

    List<Plant> getAllPlants() {
        List<Plant> list = new ArrayList<Plant>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, name, category, custom, last_used FROM plants", null);
        try {
            while (c.moveToNext()) {
                Plant p = new Plant();
                p.id = c.getLong(0);
                p.name = c.getString(1);
                p.category = c.getString(2);
                p.custom = c.getInt(3) != 0;
                p.lastUsed = c.getLong(4);
                list.add(p);
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Adds a custom plant. Returns the new id, or -1 if a plant with that name already exists. */
    long addCustomPlant(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("category", "My plants");
        v.put("custom", 1);
        return getWritableDatabase().insert("plants", null, v);
    }

    void deletePlant(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("eaten", "plant_id = ?", new String[]{String.valueOf(id)});
            db.delete("plants", "id = ?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Saves (or removes) "I ate this plant on this day". Returns the plant's new lastUsed time. */
    long setEaten(String day, long plantId, boolean eaten, long now) {
        SQLiteDatabase db = getWritableDatabase();
        if (eaten) {
            ContentValues v = new ContentValues();
            v.put("day", day);
            v.put("plant_id", plantId);
            db.insertWithOnConflict("eaten", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            ContentValues u = new ContentValues();
            u.put("last_used", now);
            db.update("plants", u, "id = ?", new String[]{String.valueOf(plantId)});
            return now;
        } else {
            db.delete("eaten", "day = ? AND plant_id = ?",
                    new String[]{day, String.valueOf(plantId)});
            return -1;
        }
    }

    /** The earliest day anything was ticked (yyyy-MM-dd), or null if nothing yet. */
    String getFirstDay() {
        Cursor c = getReadableDatabase().rawQuery("SELECT MIN(day) FROM eaten", null);
        try {
            return c.moveToFirst() ? c.getString(0) : null;
        } finally {
            c.close();
        }
    }

    /** All (day -> set of plant ids) entries between two days, inclusive. */
    Map<String, Set<Long>> getEatenBetween(String firstDay, String lastDay) {
        Map<String, Set<Long>> map = new HashMap<String, Set<Long>>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, plant_id FROM eaten WHERE day >= ? AND day <= ?",
                new String[]{firstDay, lastDay});
        try {
            while (c.moveToNext()) {
                String day = c.getString(0);
                Set<Long> set = map.get(day);
                if (set == null) {
                    set = new HashSet<Long>();
                    map.put(day, set);
                }
                set.add(c.getLong(1));
            }
        } finally {
            c.close();
        }
        return map;
    }
}
