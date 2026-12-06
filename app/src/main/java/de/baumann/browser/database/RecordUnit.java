package de.baumann.browser.database;

public class RecordUnit {

    public static final String TABLE_BOOKMARK = "BOOKAMRK";
    public static final String TABLE_HISTORY = "HISTORY";
    public static final String TABLE_STANDARD = "REMOTE";
    public static final String COLUMN_TITLE = "TITLE";
    public static final String COLUMN_URL = "URL";
    public static final String COLUMN_TIME = "TIME";
    public static final String COLUMN_DOMAIN = "DOMAIN";

    public static final String CREATE_BOOKMARK = "CREATE TABLE "
            + TABLE_BOOKMARK
            + " ("
            + " " + COLUMN_TITLE + " text,"
            + " " + COLUMN_URL + " text,"
            + " " + COLUMN_TIME + " integer"
            + ")";
    public static final String CREATE_HISTORY = "CREATE TABLE "
            + TABLE_HISTORY
            + " ("
            + " " + COLUMN_TITLE + " text,"
            + " " + COLUMN_URL + " text,"
            + " " + COLUMN_TIME + " integer"
            + ")";
    public static final String CREATE_STANDARD = "CREATE TABLE "
            + TABLE_STANDARD
            + " ("
            + " " + COLUMN_DOMAIN + " text"
            + ")";
}