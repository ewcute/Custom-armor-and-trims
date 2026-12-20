package dev.armorcustomizer.model;

/** A full armor look: four slots (0=head, 1=chest, 2=legs, 3=feet). */
public final class Profile {
    public boolean enabled = true;
    public SlotStyle[] slots = newSlots();

    private static SlotStyle[] newSlots() {
        SlotStyle[] s = new SlotStyle[4];
        for (int i = 0; i < 4; i++) s[i] = new SlotStyle();
        return s;
    }

    public Profile copy() {
        Profile p = new Profile();
        p.copyFrom(this);
        return p;
    }

    public void copyFrom(Profile o) {
        enabled = o.enabled;
        for (int i = 0; i < 4; i++) slots[i].copyFrom(o.slots[i]);
    }

    /** Reset every slot to vanilla rendering (keeps the "enabled" flag). */
    public void resetSlots() {
        for (int i = 0; i < 4; i++) slots[i] = new SlotStyle();
    }

    public void sanitize() {
        SlotStyle[] fixed = newSlots();
        if (slots != null) {
            for (int i = 0; i < 4 && i < slots.length; i++) if (slots[i] != null) fixed[i] = slots[i];
        }
        slots = fixed;
        for (SlotStyle s : slots) s.sanitize();
    }
}
