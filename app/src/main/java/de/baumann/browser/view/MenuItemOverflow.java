package de.baumann.browser.view;

public class MenuItemOverflow {
    private final String title;
    private final Runnable action;
    private String value;
    private int section;
    private int iconResId;
    private boolean isSelected;

    public MenuItemOverflow(String title, int iconResId, Runnable action) {
        this.title = title;
        this.iconResId = iconResId;
        this.isSelected = true;
        this.action = action;
    }

    public MenuItemOverflow withValue(String value) {
        this.value = value;
        return this;
    }

    public MenuItemOverflow inSection(@androidx.annotation.StringRes int section) {
        this.section = section;
        return this;
    }

    public String getValue() { return value; }
    public int getSection() { return section; }

    public Runnable getAction() { return action; }

    public MenuItemOverflow(String title, int iconResId, boolean isSelected) {
        this.title = title;
        this.iconResId = iconResId;
        this.isSelected = isSelected;
        this.action = null;
    }

    public void setIconResId(int iconResId) {
        this.iconResId = iconResId;
    }

    public String getTitle() { return title; }
    public int getIconResId() { return iconResId; }
    public boolean isSelected() { return isSelected; }
    public void setSelected(boolean selected) { isSelected = selected; }
}