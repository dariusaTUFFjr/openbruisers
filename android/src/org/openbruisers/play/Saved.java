package org.openbruisers.play;

import android.content.Context;
import android.content.SharedPreferences;

/** The player's touch settings on this phone. */
final class Saved {
    private static final int USUAL = 45;

    private final SharedPreferences store;

    Saved(Context context) {
        store = context.getSharedPreferences("touch", 0);
    }

    Custom layout(Layouts.Mode mode) {
        return Custom.parse(store.getString(mode.name(), ""));
    }

    void layout(Layouts.Mode mode, Custom custom) {
        store.edit().putString(mode.name(), custom.text()).apply();
    }

    /** How solid the buttons look, from 0 (not seen, but they work) to 100. */
    int opacity() {
        return within(store.getInt("opacity", USUAL));
    }

    void opacity(int percent) {
        store.edit().putInt("opacity", within(percent)).apply();
    }

    private static int within(int percent) {
        return Math.max(0, Math.min(100, percent));
    }
}
