package dev.armorcustomizer.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Everything saved to config/armorcustomizer.json. */
public final class ModConfig {
    public int configVersion = 1;
    /** How the local player's own armor looks (to the local player only). */
    public Profile self = new Profile();
    /** Applied to every other player unless they have their own active profile or are excluded. */
    public Profile global = new Profile();
    /** Per-player overrides, key = player UUID string. */
    public Map<String, PlayerEntry> players = new LinkedHashMap<>();
    /** Named, user-saved presets. */
    public Map<String, Profile> presets = new LinkedHashMap<>();
    /**
     * If false (default) a custom style only replaces armor that is actually worn.
     * If true, cosmetic armor is also drawn on bare slots.
     */
    public boolean showOnEmptySlots = false;

    public void sanitize() {
        if (self == null) self = new Profile();
        if (global == null) global = new Profile();
        if (players == null) players = new LinkedHashMap<>();
        if (presets == null) presets = new LinkedHashMap<>();
        self.sanitize();
        global.sanitize();
        players.values().removeIf(e -> e == null);
        presets.values().removeIf(p -> p == null);
        players.values().forEach(PlayerEntry::sanitize);
        presets.values().forEach(Profile::sanitize);
    }
}
