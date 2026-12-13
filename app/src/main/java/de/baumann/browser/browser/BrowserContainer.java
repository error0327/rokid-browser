package de.baumann.browser.browser;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import de.baumann.browser.view.NinjaWebView;

public class BrowserContainer {

    // CopyOnWriteArrayList ist inhärent thread-sicher für Lese- und Schreibzugriffe
    private static final List<AlbumController> list = new CopyOnWriteArrayList<>();

    public static AlbumController get(int index) {
        // Verhindert IndexOutOfBounds-Crashs
        if (index >= 0 && index < list.size()) {
            return list.get(index);
        }
        return null;
    }

    public static void add(AlbumController controller) {
        if (controller != null) {
            list.add(controller);
        }
    }

    public static void add(AlbumController controller, int index) {
        if (controller != null && index >= 0 && index <= list.size()) {
            list.add(index, controller);
        }
    }

    public static void replace(int index, NinjaWebView replacement) {
        AlbumController old = list.set(index, replacement);
        for (AlbumController tab : list) {
            if (tab instanceof NinjaWebView web && web.getPredecessor() == old) {
                web.setPredecessor(replacement);
            }
        }
    }

    public static void remove(AlbumController controller) {
        if (controller == null) return;

        // Sicherer Cast: Prüfen, ob es wirklich ein NinjaWebView ist
        if (controller instanceof NinjaWebView) {
            ((NinjaWebView) controller).destroy();
        }
        list.remove(controller);
    }

    public static int indexOf(AlbumController controller) {
        return list.indexOf(controller);
    }

    // Gibt eine nicht-modifizierbare Ansicht zurück, damit niemand von außen die Liste unkontrolliert leert
    public static List<AlbumController> list() {
        return java.util.Collections.unmodifiableList(list);
    }

    public static int size() {
        return list.size();
    }

    public static void clear() {
        for (AlbumController albumController : list) {
            if (albumController instanceof NinjaWebView) {
                ((NinjaWebView) albumController).destroy();
            }
        }
        list.clear();
    }
}