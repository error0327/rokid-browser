package de.baumann.browser.view;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Rows are in physical left-to-right order, independent of the system locale. */
public enum KeyboardLanguage {
    EN("English", "abcde fghij klmno pqrst uvwxyz", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
    AR("العربية", "ابتثج حخدذر زسشصض طظعغف قكلمن هويىة ءآأإؤئ",
            "ضصثقفغعهخحج", "شسيبلاتنمكد", "ئءؤرىةوزظذ"),
    HE("עברית", "אבגדה וזחטי כלמנס עפצקר שת ךםןףץ", "קראטוןםפ", "שדגכעיחלךף", "זסבהנמצתץ");

    public static final String FULL = "rokid_full_keyboard";
    static final String CURRENT = "rokid_keyboard_current";
    public final String label;
    final String[] groups;
    final String[] rows;

    KeyboardLanguage(String label, String groups, String... rows) {
        this.label = label;
        this.groups = groups.split(" ");
        this.rows = rows;
    }

    public String preference() { return "rokid_keyboard_" + name(); }

    public static List<KeyboardLanguage> enabled(SharedPreferences prefs) {
        List<KeyboardLanguage> result = new ArrayList<>();
        for (KeyboardLanguage language : values()) {
            if (prefs.getBoolean(language.preference(), language == EN)) result.add(language);
        }
        if (result.isEmpty()) result.add(EN);
        return result;
    }
}
