package de.baumann.browser.database;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

public class RecordAction {
    public static final int HISTORY_ITEM = 0;
    public static final int BOOKMARK_ITEM = 2;
    private final RecordHelper helper;
    private SQLiteDatabase database;

    public RecordAction(Context context) {
        this.helper = new RecordHelper(context);
    }

    public void open(boolean rw) {
        database = rw ? helper.getWritableDatabase() : helper.getReadableDatabase();
    }

    public void close() {
        helper.close();
    }

    public void addBookmark(Record record) {
        if (isInvalidRecord(record)) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put(RecordUnit.COLUMN_TITLE, record.getTitle().trim());
        values.put(RecordUnit.COLUMN_URL, record.getUrl().trim());
        // Design-Workaround beibehalten: IconColor wird in Spalte TIME gesichert
        values.put(RecordUnit.COLUMN_TIME, record.getIconColor());
        database.insert(RecordUnit.TABLE_BOOKMARK, null, values);
    }

    public List<Record> listBookmark(Context context, boolean filter, long filterBy) {
        List<Record> list = new LinkedList<>();
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
        String sortBy = Objects.requireNonNull(sp.getString("sort_bookmark", "title"));
        // Mappe "time" auf den echten Spaltennamen für die SQL-Sortierung
        String sqlSortBy = sortBy.equals("time") ? RecordUnit.COLUMN_TIME : sortBy;

        try (Cursor cursor = database.query(
                RecordUnit.TABLE_BOOKMARK,
                new String[]{
                        RecordUnit.COLUMN_TITLE,
                        RecordUnit.COLUMN_URL,
                        RecordUnit.COLUMN_TIME
                },
                null,
                null,
                null,
                null,
                sqlSortBy + " COLLATE NOCASE"
        )) {
            while (cursor.moveToNext()) {
                Record record = getRecord(cursor, BOOKMARK_ITEM);
                if (filter) {
                    if (record.getIconColor() == filterBy) {
                        list.add(record);
                    }
                } else {
                    list.add(record);
                }
            }
        }
        // Sortierung im RAM (Wichtig, da in TIME eigentlich Farben liegen)
        if (sortBy.equals("time")) {
            list.sort(Comparator.comparing(Record::getTitle));
            list.sort(Comparator.comparingLong(Record::getIconColor));
        }
        if (sp.getBoolean("sort_bookmarkDomain", false)) {
            list.sort(Comparator.comparing(Record::getDomain));
        }
        Collections.reverse(list);
        return list;
    }

    public void addHistory(Record record) {
        if (isInvalidRecord(record)) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put(RecordUnit.COLUMN_TITLE, record.getTitle().trim());
        values.put(RecordUnit.COLUMN_URL, record.getUrl().trim()); // Korrigiert: getUrl() statt getURL()
        values.put(RecordUnit.COLUMN_TIME, record.getTime());
        database.insert(RecordUnit.TABLE_HISTORY, null, values);
    }

    public List<Record> listHistory(Context context) {
        List<Record> list = new ArrayList<>();

        try (Cursor cursor = database.query(
                RecordUnit.TABLE_HISTORY,
                new String[]{
                        RecordUnit.COLUMN_TITLE,
                        RecordUnit.COLUMN_URL,
                        RecordUnit.COLUMN_TIME
                },
                null,
                null,
                null,
                null,
                RecordUnit.COLUMN_TIME + " ASC" // Letzte Verläufe chronologisch unten
        )) {
            while (cursor.moveToNext()) {
                list.add(getRecord(cursor, HISTORY_ITEM));
            }
        }

        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
        if (sp.getBoolean("sort_historyDomain", false)) {
            list.sort(Comparator.comparing(Record::getDomain));
        }
        return list;
    }

    public void addDomain(String domain, String table) {
        if (isStringEmpty(domain)) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put(RecordUnit.COLUMN_DOMAIN, domain.trim());
        database.insert(table, null, values);
    }

    public void deleteDomain(String domain, String table) {
        if (isStringEmpty(domain)) {
            return;
        }
        database.delete(table, RecordUnit.COLUMN_DOMAIN + "=?", new String[]{domain.trim()});
    }

    public List<String> listDomains(String table) {
        List<String> list = new ArrayList<>();
        try (Cursor cursor = database.query(
                table,
                new String[]{RecordUnit.COLUMN_DOMAIN},
                null,
                null,
                null,
                null,
                RecordUnit.COLUMN_DOMAIN
        )) {
            while (cursor.moveToNext()) {
                list.add(cursor.getString(0));
            }
        }
        return list;
    }

    public boolean checkUrl(String url, String table) {
        if (isStringEmpty(url)) {
            return false;
        }
        try (Cursor cursor = database.query(
                table,
                new String[]{RecordUnit.COLUMN_URL},
                RecordUnit.COLUMN_URL + "=?",
                new String[]{url.trim()},
                null,
                null,
                null
        )) {
            return cursor.moveToFirst();
        }
    }

    public void deleteURL(String url, String table) {
        if (isStringEmpty(url)) {
            return;
        }
        database.delete(table, RecordUnit.COLUMN_URL + "=?", new String[]{url.trim()});
    }

    public void clearTable(String table) {
        // Nutze das offizielle API-Kommando anstelle von rohem SQL
        database.delete(table, null, null);
    }

    public List<Record> listEntries(Activity activity) {
        List<Record> list = new ArrayList<>();

        // SICHERHEIT: Falls die DB noch nicht geöffnet wurde, öffnen wir sie hier lesend
        boolean needToClose = false;
        if (database == null || !database.isOpen()) {
            open(false);
            needToClose = true;
        }

        try {
            list.addAll(listBookmark(activity, false, 0));
            list.addAll(listHistory(activity.getApplicationContext()));
        } finally {
            // Nur schließen, wenn wir sie auch in dieser Methode geöffnet haben
            if (needToClose) {
                close();
            }
        }

        return list;
    }


    // --- Private Helper-Methoden ---

    private Record getRecord(Cursor cursor, int type) {
        Record record = new Record();
        record.setTitle(cursor.getString(0));
        record.setUrl(cursor.getString(1)); // Korrigiert: setUrl statt setURL

        long rawTime = cursor.getLong(2);
        if (type == BOOKMARK_ITEM) {
            record.setIconColor(rawTime);
            record.setTime(0L); // Tipp: 0L statt 0 nutzen, da es ein long-Feld ist
        } else {
            record.setTime(rawTime);
        }
        return record;
    }

    private boolean isInvalidRecord(Record record) {
        return record == null
                || isStringEmpty(record.getTitle())
                || isStringEmpty(record.getUrl()) // Korrigiert: getUrl statt getURL
                || record.getTime() < 0L;
    }

    private boolean isStringEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }
}
