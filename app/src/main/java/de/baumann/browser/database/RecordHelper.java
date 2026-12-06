package de.baumann.browser.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

class RecordHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "Ninja4.db";
    private static final int DATABASE_VERSION = 5;

    RecordHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL(RecordUnit.CREATE_HISTORY);
        database.execSQL(RecordUnit.CREATE_BOOKMARK);
        database.execSQL(RecordUnit.CREATE_STANDARD);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        int upgradeTo = oldVersion + 1;
        while (upgradeTo <= newVersion) {
            switch (upgradeTo) {
                case 2:
                    database.execSQL(RecordUnit.CREATE_BOOKMARK);
                    break;
                case 3:
                    database.execSQL(RecordUnit.CREATE_STANDARD);
                    break;
                case 4:
                    break;
                case 5:
                    // Löscht alle drei alten Tabellen restlos von den Geräten der Bestandsnutzer
                    database.execSQL("DROP TABLE IF EXISTS GRID");
                    database.execSQL("DROP TABLE IF EXISTS JAVASCRIPT");
                    database.execSQL("DROP TABLE IF EXISTS COOKIE");
                    break;
            }
            upgradeTo++;
        }
    }
}