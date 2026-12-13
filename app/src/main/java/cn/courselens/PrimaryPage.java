package cn.courselens;

import android.os.Bundle;

/** Shared destinations for the dock, drawer and external OPEN_TAB intents. */
enum PrimaryPage {
    TIMETABLE(0, "timetable", "课表", R.drawable.ic_calendar, R.drawable.ic_calendar_filled),
    TASKS(1, "tasks", "任务", R.drawable.ic_tasks, R.drawable.ic_tasks_filled),
    PARCELS(2, "parcels", "快递", R.drawable.ic_parcel, R.drawable.ic_parcel_filled),
    AI(3, "ai", "AI", R.drawable.ic_chat_outline, R.drawable.ic_chat);

    static final String EXTRA = "primaryTab";
    private static final PrimaryPage[] PAGES = new PrimaryPage[values().length];
    static {
        for (PrimaryPage page : values()) PAGES[page.index] = page;
    }
    static final int COUNT = PAGES.length;

    final int index;
    final String key, label;
    private final int outline, filled;

    PrimaryPage(int index, String key, String label, int outline, int filled) {
        this.index = index;
        this.key = key;
        this.label = label;
        this.outline = outline;
        this.filled = filled;
    }

    static PrimaryPage at(int index) {
        return index < 0 || index >= COUNT ? null : PAGES[index];
    }

    String drawerLabel() {
        return this == AI ? "AI 助手" : label;
    }

    int icon(boolean selected) {
        return selected ? filled : outline;
    }

    boolean backToTimetable() {
        return this == TASKS || this == PARCELS;
    }

    // Retain the existing Bundle keys across Activity recreation and upgrades.
    void save(Bundle state) {
        state.putBoolean("aiVisible", this == AI);
        state.putBoolean("tasksVisible", this == TASKS);
        state.putBoolean("parcelsVisible", this == PARCELS);
        state.putBoolean("settingsFromAi", this == AI);
        state.putBoolean("settingsFromParcel", this == PARCELS);
    }

    static PrimaryPage restore(Bundle state) {
        boolean settings = state.getBoolean("appSettingsVisible");
        if (state.getBoolean("aiVisible") || settings && state.getBoolean("settingsFromAi")) return AI;
        if (state.getBoolean("parcelsVisible") || settings && state.getBoolean("settingsFromParcel")) return PARCELS;
        if (state.getBoolean("tasksVisible")) return TASKS;
        return TIMETABLE;
    }
}
