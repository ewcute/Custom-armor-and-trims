package dev.armorcustomizer.gui;

import com.google.gson.JsonParseException;
import dev.armorcustomizer.config.ConfigManager;
import dev.armorcustomizer.model.ModConfig;
import dev.armorcustomizer.model.PlayerEntry;
import dev.armorcustomizer.model.Profile;
import dev.armorcustomizer.model.SlotStyle;
import dev.armorcustomizer.render.StyleManager;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * Version-independent configuration screen: all widgets and logic live here.
 * The per-version subclasses only draw the 3D preview (the one part whose GUI API was renamed in 26.x).
 */
public abstract class ArmorScreenBase extends Screen {
    private enum Target { SELF, GLOBAL, PLAYER }

    private static final String[] SLOT_NAMES = {"Head", "Body", "Legs", "Feet"};
    private static final int[] PRESET_COLORS = {
            0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
            0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    private static final int LEFT = 8, RIGHT = 144, COL_W = 130, ROW = 22;

    private Target target = Target.SELF;
    private int slot = 1;
    private int playerIndex = 0;
    private List<Player> players = new ArrayList<>();
    private String selectedPreset;
    private String status = "";

    private EditBox hexBox;
    private Button swatch;
    private final ChannelSlider[] sliders = new ChannelSlider[3];
    private EditBox presetName;
    private StringWidget statusWidget;
    private boolean updatingColor;

    protected ArmorScreenBase() {
        super(Component.literal("Armor Customizer"));
    }

    // ------------------------------------------------------------------ helpers for subclasses
    /** The profile currently being edited (what the 3D preview should show). */
    protected final Profile previewProfile() { return currentProfile(); }

    protected final int previewX1() { return 282; }
    protected final int previewX2() { return Math.max(previewX1() + 40, this.width - 8); }
    protected final int previewY1() { return 22; }
    protected final int previewY2() { return Math.max(previewY1() + 60, this.height - 48); }

    protected final void withPreview(Runnable draw) {
        StyleManager.beginPreview(currentProfile());
        try { draw.run(); } finally { StyleManager.endPreview(); }
    }

    // ------------------------------------------------------------------ state
    private Profile currentProfile() {
        ModConfig cfg = ConfigManager.get();
        switch (target) {
            case GLOBAL:
                return cfg.global;
            case PLAYER:
                if (!players.isEmpty()) {
                    Player p = players.get(playerIndex);
                    PlayerEntry e = cfg.players.computeIfAbsent(p.getUUID().toString(), k -> new PlayerEntry());
                    e.name = p.getName().getString();
                    return e.profile;
                }
                return cfg.self;
            default:
                return cfg.self;
        }
    }

    private PlayerEntry currentEntry() {
        if (target != Target.PLAYER || players.isEmpty()) return null;
        currentProfile(); // makes sure the entry exists
        return ConfigManager.get().players.get(players.get(playerIndex).getUUID().toString());
    }

    /** Editing a per-player profile implicitly activates it. */
    private void touch() {
        if (target == Target.PLAYER) currentProfile().enabled = true;
    }

    private List<Player> visiblePlayers() {
        List<Player> out = new ArrayList<>();
        ClientLevel level = this.minecraft == null ? null : this.minecraft.level;
        if (level == null) return out;
        out.addAll(level.players());
        out.removeIf(p -> this.minecraft.player != null && p.getUUID().equals(this.minecraft.player.getUUID()));
        out.sort(Comparator.comparing(p -> p.getName().getString().toLowerCase()));
        return out;
    }

    private void setStatus(String s) {
        status = s;
        if (statusWidget != null) statusWidget.setMessage(Component.literal(s));
    }

    // ------------------------------------------------------------------ widgets
    private Button button(int x, int y, int w, int h, String text, Button.OnPress press) {
        return addRenderableWidget(Button.builder(Component.literal(text), press).bounds(x, y, w, h).build());
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    /** [<] [current value] [>] row cycling through {@code options}. */
    private void cycleRow(int x, int y, List<String> options, String current,
                          Function<String, Component> label, Consumer<String> setter) {
        int idx = Math.max(0, options.indexOf(current));
        if (options.isEmpty()) {
            button(x, y, COL_W, 20, "(none available)", b -> { }).active = false;
            return;
        }
        Runnable prev = () -> { setter.accept(options.get((idx - 1 + options.size()) % options.size())); touch(); rebuildWidgets(); };
        Runnable next = () -> { setter.accept(options.get((idx + 1) % options.size())); touch(); rebuildWidgets(); };
        button(x, y, 20, 20, "<", b -> prev.run());
        addRenderableWidget(Button.builder(label.apply(options.get(idx)), b -> next.run())
                .bounds(x + 22, y, COL_W - 44, 20).build());
        button(x + COL_W - 20, y, 20, 20, ">", b -> next.run());
    }

    @Override
    protected void init() {
        ModConfig cfg = ConfigManager.get();
        players = visiblePlayers();
        if (target == Target.PLAYER && players.isEmpty()) target = Target.SELF;
        if (playerIndex >= players.size()) playerIndex = 0;

        Profile profile = currentProfile();
        SlotStyle st = profile.slots[slot];
        final boolean custom = st.mode == SlotStyle.Mode.CUSTOM;

        addRenderableWidget(new StringWidget(LEFT, 8, 90, 10, this.title, this.font));
        statusWidget = addRenderableWidget(new StringWidget(100, 8, 174, 10, Component.literal(status), this.font));

        // ---------------- column A: target, slot, armor, trim
        int y = 22;
        String targetLabel = target == Target.SELF ? "Me" : target == Target.GLOBAL ? "All other players" : "One player";
        button(LEFT, y, COL_W, 20, "Edit: " + targetLabel, b -> {
            Target[] all = Target.values();
            Target next = all[(target.ordinal() + 1) % all.length];
            if (next == Target.PLAYER && visiblePlayers().isEmpty()) next = Target.SELF;
            target = next;
            rebuildWidgets();
        });
        y += ROW;

        if (target == Target.PLAYER) {
            button(LEFT, y, COL_W, 20, "Player: " + players.get(playerIndex).getName().getString(), b -> {
                playerIndex = (playerIndex + 1) % players.size();
                rebuildWidgets();
            });
            y += ROW;
        }

        button(LEFT, y, COL_W, 20, "Active: " + onOff(profile.enabled), b -> {
            profile.enabled = !profile.enabled;
            rebuildWidgets();
        });
        y += ROW;

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = button(LEFT + i * 33, y, 31, 20, SLOT_NAMES[i], x -> { slot = idx; rebuildWidgets(); });
            b.active = i != slot;
        }
        y += ROW;

        button(LEFT, y, COL_W, 20, "Mode: " + switch (st.mode) {
            case ACTUAL -> "Vanilla";
            case CUSTOM -> "Custom";
            case HIDDEN -> "Hidden";
        }, b -> {
            st.mode = SlotStyle.Mode.values()[(st.mode.ordinal() + 1) % SlotStyle.Mode.values().length];
            touch();
            rebuildWidgets();
        });
        y += ROW;

        if (custom) {
            List<String> items = new ArrayList<>();
            items.add(""); // "" = keep the actually worn item
            items.addAll(StyleManager.armorItemIds(StyleManager.SLOTS[slot]));
            cycleRow(LEFT, y, items, st.item == null ? "" : st.item,
                    id -> id.isEmpty() ? Component.literal("Keep worn armor") : StyleManager.itemName(id),
                    id -> st.item = id.isEmpty() ? null : id);
            y += ROW;

            button(LEFT, y, COL_W, 20, "Trim: " + onOff(st.trim), b -> { st.trim = !st.trim; touch(); rebuildWidgets(); });
            y += ROW;

            if (st.trim) {
                cycleRow(LEFT, y, StyleManager.trimPatternIds(), st.pattern,
                        id -> StyleManager.trimName(id, true), id -> st.pattern = id);
                y += ROW;
                cycleRow(LEFT, y, StyleManager.trimMaterialIds(), st.material,
                        id -> StyleManager.trimName(id, false), id -> st.material = id);
            }
        }

        // ---------------- column B: leather colour
        int by = 22;
        boolean showColor = custom && (st.item == null || StyleManager.isDyeable(st.item));
        if (showColor) {
            hexBox = new EditBox(this.font, RIGHT, by, 84, 18, Component.literal("Hex colour"));
            hexBox.setMaxLength(7);
            hexBox.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
            hexBox.setValue(hex(st.color));
            hexBox.setResponder(s -> {
                if (updatingColor) return;
                String t = s.startsWith("#") ? s.substring(1) : s;
                if (t.length() == 6) setColor(st, Integer.parseInt(t, 16), false);
            });
            addRenderableWidget(hexBox);
            swatch = addRenderableWidget(Button.builder(swatchText("████", st.color), b -> { })
                    .bounds(RIGHT + 86, by, 44, 18).build());
            swatch.active = false;
            by += ROW;

            for (int i = 0; i < PRESET_COLORS.length; i++) {
                final int c = PRESET_COLORS[i];
                addRenderableWidget(Button.builder(swatchText("■", c), b -> setColor(st, c, true))
                        .bounds(RIGHT + (i % 8) * 16, by + (i / 8) * 16, 16, 14).build());
            }
            by += 34;

            String[] names = {"Red", "Green", "Blue"};
            for (int i = 0; i < 3; i++) {
                final int shift = 16 - 8 * i;
                sliders[i] = addRenderableWidget(new ChannelSlider(RIGHT, by, COL_W, 18, names[i],
                        (st.color >> shift) & 0xFF,
                        v -> setColor(st, (st.color & ~(0xFF << shift)) | (v << shift), true)));
                by += 20;
            }
            by += 2;
            button(RIGHT, by, COL_W, 20, "Color -> all pieces", b -> {
                for (SlotStyle s : profile.slots) s.color = st.color;
                touch();
                setStatus("Colour applied to all pieces");
            });
            by += ROW;
        }

        PlayerEntry entry = currentEntry();
        if (entry != null) {
            button(RIGHT, by, COL_W, 20, "Excluded from global: " + (entry.excludedFromGlobal ? "YES" : "NO"), b -> {
                entry.excludedFromGlobal = !entry.excludedFromGlobal;
                rebuildWidgets();
            });
        }

        // ---------------- bottom strip: presets, import/export, reset
        int y1 = this.height - 44, y2 = this.height - 22;
        presetName = new EditBox(this.font, LEFT, y1, 70, 20, Component.literal("Preset name"));
        presetName.setMaxLength(32);
        presetName.setHint(Component.literal("Preset name"));
        addRenderableWidget(presetName);
        button(LEFT + 72, y1, 36, 20, "Save", b -> savePreset(cfg, profile));
        List<String> names = new ArrayList<>(cfg.presets.keySet());
        button(LEFT + 110, y1, 76, 20, selectedPreset == null ? "Preset: -" : "Preset: " + selectedPreset, b -> {
            if (names.isEmpty()) return;
            int i = selectedPreset == null ? -1 : names.indexOf(selectedPreset);
            selectedPreset = names.get((i + 1) % names.size());
            rebuildWidgets();
        });
        button(LEFT + 188, y1, 40, 20, "Load", b -> {
            Profile p = selectedPreset == null ? null : cfg.presets.get(selectedPreset);
            if (p == null) { setStatus("Pick a preset first"); return; }
            boolean wasEnabled = profile.enabled;
            profile.copyFrom(p);
            profile.enabled = wasEnabled;
            touch();
            setStatus("Loaded " + selectedPreset);
            rebuildWidgets();
        });
        button(LEFT + 230, y1, 36, 20, "Del", b -> {
            if (selectedPreset != null && cfg.presets.remove(selectedPreset) != null) {
                setStatus("Deleted " + selectedPreset);
                selectedPreset = null;
                ConfigManager.save();
                rebuildWidgets();
            }
        });

        button(LEFT, y2, 62, 20, "Export", b -> {
            this.minecraft.keyboardHandler.setClipboard(ConfigManager.exportProfile(profile));
            setStatus("Copied to clipboard");
        });
        button(LEFT + 64, y2, 62, 20, "Import", b -> {
            try {
                Profile p = ConfigManager.importProfile(this.minecraft.keyboardHandler.getClipboard());
                boolean wasEnabled = profile.enabled;
                profile.copyFrom(p);
                profile.enabled = wasEnabled;
                touch();
                setStatus("Imported from clipboard");
                rebuildWidgets();
            } catch (JsonParseException | IllegalStateException e) {
                setStatus("Clipboard has no valid preset");
            }
        });
        button(LEFT + 128, y2, 62, 20, "Reset", b -> {
            profile.resetSlots();
            setStatus("Reset to default");
            rebuildWidgets();
        });
        button(LEFT + 192, y2, 74, 20, "Empty: " + onOff(cfg.showOnEmptySlots), b -> {
            cfg.showOnEmptySlots = !cfg.showOnEmptySlots;
            rebuildWidgets();
        });
    }

    private void savePreset(ModConfig cfg, Profile profile) {
        String name = presetName.getValue().trim();
        if (name.isEmpty()) name = selectedPreset == null ? "" : selectedPreset;
        if (name.isEmpty()) { setStatus("Type a preset name first"); return; }
        Profile copy = profile.copy();
        copy.enabled = true;
        cfg.presets.put(name, copy);
        selectedPreset = name;
        ConfigManager.save();
        setStatus("Saved " + name);
        rebuildWidgets();
    }

    // ------------------------------------------------------------------ colour
    private static String hex(int rgb) { return String.format("#%06X", rgb & 0xFFFFFF); }

    private static Component swatchText(String text, int rgb) {
        return Component.literal(text).withStyle(s -> s.withColor(rgb & 0xFFFFFF));
    }

    private void setColor(SlotStyle st, int rgb, boolean updateHex) {
        st.color = rgb & 0xFFFFFF;
        touch();
        if (updatingColor) return;
        updatingColor = true;
        try {
            if (updateHex && hexBox != null) hexBox.setValue(hex(st.color));
            for (int i = 0; i < 3; i++) if (sliders[i] != null) sliders[i].set((st.color >> (16 - 8 * i)) & 0xFF);
            if (swatch != null) swatch.setMessage(swatchText("████", st.color));
        } finally {
            updatingColor = false;
        }
    }

    private static final class ChannelSlider extends AbstractSliderButton {
        private final String label;
        private final IntConsumer onChange;

        ChannelSlider(int x, int y, int w, int h, String label, int value, IntConsumer onChange) {
            super(x, y, w, h, Component.empty(), value / 255.0);
            this.label = label;
            this.onChange = onChange;
            updateMessage();
        }

        void set(int v) { this.value = v / 255.0; updateMessage(); }

        @Override protected void updateMessage() {
            setMessage(Component.literal((label == null ? "" : label + ": ") + (int) Math.round(this.value * 255)));
        }

        @Override protected void applyValue() {
            if (onChange != null) onChange.accept((int) Math.round(this.value * 255));
        }
    }

    // ------------------------------------------------------------------ lifecycle
    @Override public boolean isPauseScreen() { return false; }

    /** Called by vanilla whenever the screen closes (Esc, keybind, world change...). */
    @Override public void removed() {
        ConfigManager.save();
        super.removed();
    }
}
