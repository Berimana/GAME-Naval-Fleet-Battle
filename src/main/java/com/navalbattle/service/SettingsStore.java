package com.navalbattle.service;

import com.navalbattle.model.Flag;

import java.util.prefs.Preferences;

/**
 * Remembers small settings between launches.
 * <p>
 * LEARNING NOTE: {@link Preferences} stores key/value pairs in an OS-specific place
 * (the registry on Windows, a plist on macOS, ~/.java on Linux) - no file handling needed.
 */
public class SettingsStore {

    private final Preferences prefs = Preferences.userNodeForPackage(SettingsStore.class);

    public String lastName() { return prefs.get("lastName", "Commander"); }
    public void setLastName(String name) { prefs.put("lastName", name); }

    public Flag lastFlag() {
        try {
            return Flag.valueOf(prefs.get("lastFlag", Flag.FRANCE.name()));
        } catch (IllegalArgumentException e) {
            return Flag.FRANCE;
        }
    }
    public void setLastFlag(Flag flag) { prefs.put("lastFlag", flag.name()); }

    public boolean soundOn() { return prefs.getBoolean("sound", true); }
    public void setSoundOn(boolean on) { prefs.putBoolean("sound", on); }
}
