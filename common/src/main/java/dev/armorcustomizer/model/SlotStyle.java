package dev.armorcustomizer.model;

/** Cosmetic look for ONE armor slot. Pure data; never touches real items. */
public final class SlotStyle {
    public enum Mode { ACTUAL, CUSTOM, HIDDEN }

    /** ACTUAL = vanilla rendering, CUSTOM = use the fields below, HIDDEN = draw nothing. */
    public Mode mode = Mode.ACTUAL;
    /** Registry id of the armor item whose model/texture is shown. null = keep the actually worn item. */
    public String item = null;
    /** 0xRRGGBB, only used when the shown item is dyeable (leather armor etc.). */
    public int color = 0xA06540;
    /** In CUSTOM mode: false = no trim, true = show the trim below. */
    public boolean trim = false;
    public String pattern = "minecraft:sentry";
    public String material = "minecraft:iron";

    public SlotStyle copy() {
        SlotStyle s = new SlotStyle();
        s.copyFrom(this);
        return s;
    }

    public void copyFrom(SlotStyle o) {
        mode = o.mode;
        item = o.item;
        color = o.color;
        trim = o.trim;
        pattern = o.pattern;
        material = o.material;
    }

    public void sanitize() {
        if (mode == null) mode = Mode.ACTUAL;
        if (item != null && item.isBlank()) item = null;
        color &= 0xFFFFFF;
        if (pattern == null || pattern.isBlank()) pattern = "minecraft:sentry";
        if (material == null || material.isBlank()) material = "minecraft:iron";
    }

    /** Cache key for synthetic stacks. */
    public String key() {
        return item + '|' + color + '|' + trim + '|' + pattern + '|' + material;
    }
}
