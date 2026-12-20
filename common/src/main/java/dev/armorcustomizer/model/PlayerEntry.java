package dev.armorcustomizer.model;

/** Per-player override, keyed by UUID in {@link ModConfig#players}. */
public final class PlayerEntry {
    public String name = "";
    /** If true and this player's own profile is inactive, the global profile is NOT applied to them. */
    public boolean excludedFromGlobal = false;
    public Profile profile = newInactiveProfile();

    private static Profile newInactiveProfile() {
        Profile p = new Profile();
        p.enabled = false; // becomes active as soon as the user edits it
        return p;
    }

    public void sanitize() {
        if (name == null) name = "";
        if (profile == null) profile = newInactiveProfile();
        profile.sanitize();
    }
}
