package de.baumann.browser.view;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager; // AndroidX Fix für deprecated PreferenceManager
import android.widget.Toast;
import java.util.Random;

/**
 * CatToast – Ein maßgeschneiderter Toast, der Katzen-Emojis am Textende anzeigt,
 * sofern der Katzen-Modus in den SharedPreferences aktiviert ist.
 */
public class CatToast {

    private static final String PREF_CAT_MODE = "cat_mode_enabled";
    private static final Random RANDOM = new Random();

    private static final String[] CATS = {
            "😻", "😸", "😽", // 0-2: Lieb   (Herzchen-Augen, Grinsend mit Lachfalten, Kuss-Katze)
            "😾", "😿", "🙀", // 3-5: Böse   (Schmollend/Zornig, Traurig weinend, Schockiert/Erschrocken)
            "😼", "😹", "😽"  // 6-8: Normal (Ausgefallen: Süffisantes Grinsen, Tränen vor Lachen, Kuss-Katze)
    };

    // Liefert das passende Emoji kompakt berechnet
    private static String getCatEmoji(int catType) {
        return switch (catType) {
            case 1 -> CATS[RANDOM.nextInt(3)];       // 0 bis 2
            case 2 -> CATS[3 + RANDOM.nextInt(3)];   // 3 bis 5
            case 3 -> CATS[6 + RANDOM.nextInt(3)];   // 6 bis 8
            case 4 -> CATS[RANDOM.nextInt(9)];       // 0 bis 8 (Alle)
            default -> "";
        };
    }

    // --- Overloads für String-Ressourcen ---
    public static void show(Context context, int stringResId) { show(context, stringResId, 0); }
    public static void show(Context context, int stringResId, int catType) { show(context, context.getString(stringResId), catType); }

    // --- Overloads für direkte Strings ---
    public static void show(Context context, String text) { show(context, text, 0); }
    public static void show(Context context, String text, int catType) {
        if (text == null) text = "";

        // AndroidX PreferenceManager lädt die Standard-Einstellungen
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        int finalCatType = prefs.getBoolean(PREF_CAT_MODE, false) ? catType : 0;

        String emoji = getCatEmoji(finalCatType);
        Toast.makeText(context, emoji.isEmpty() ? text : text + " " + emoji, Toast.LENGTH_SHORT).show();
    }
}
