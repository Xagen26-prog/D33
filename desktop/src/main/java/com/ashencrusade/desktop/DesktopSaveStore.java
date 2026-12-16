package com.ashencrusade.desktop;

import java.util.prefs.Preferences;

/** Desktop persistence adapter. Uses a dedicated Ashen Crusade preference node. */
public final class DesktopSaveStore {
    private final Preferences preferences = Preferences.userRoot().node("com/ashencrusade/game");

    public String getString(String key, String fallback) {
        return preferences.get(key, fallback);
    }

    public int getInt(String key, int fallback) {
        return preferences.getInt(key, fallback);
    }

    public long getLong(String key, long fallback) { return preferences.getLong(key, fallback); }

    public float getFloat(String key, float fallback) {
        return preferences.getFloat(key, fallback);
    }

    public boolean getBoolean(String key, boolean fallback) {
        return preferences.getBoolean(key, fallback);
    }

    public void putString(String key, String value) { preferences.put(key, value); }
    public void putInt(String key, int value) { preferences.putInt(key, value); }
    public void putLong(String key, long value) { preferences.putLong(key, value); }
    public void putFloat(String key, float value) { preferences.putFloat(key, value); }
    public void putBoolean(String key, boolean value) { preferences.putBoolean(key, value); }

    public void flush() {
        try {
            preferences.flush();
        } catch (java.util.prefs.BackingStoreException e) {
            throw new IllegalStateException("Could not save Ashen Crusade preferences", e);
        }
    }
}
