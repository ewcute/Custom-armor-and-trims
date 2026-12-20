package dev.armorcustomizer.render;

import dev.armorcustomizer.config.ConfigManager;
import dev.armorcustomizer.model.ModConfig;
import dev.armorcustomizer.model.PlayerEntry;
import dev.armorcustomizer.model.Profile;
import dev.armorcustomizer.model.SlotStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Core of the mod. Strictly client-side and render-only.
 *
 * How it works: right after vanilla copies a player's equipment into the entity RENDER STATE
 * (a throw-away per-frame object), we swap those four ItemStack references for synthetic ones that
 * carry the cosmetic item / dye colour / trim components. Vanilla's own armor layer then renders them,
 * so models, textures, trims, palettes and shader packs all behave exactly like real armor.
 * The player's real inventory, the server and other clients are never touched.
 */
public final class StyleManager {
    private StyleManager() {}

    public static final List<String> PATTERN_ORDER = List.of(
            "minecraft:sentry", "minecraft:dune", "minecraft:coast", "minecraft:wild", "minecraft:ward",
            "minecraft:eye", "minecraft:vex", "minecraft:tide", "minecraft:snout", "minecraft:rib",
            "minecraft:spire", "minecraft:wayfinder", "minecraft:shaper", "minecraft:silence",
            "minecraft:raiser", "minecraft:host", "minecraft:bolt", "minecraft:flow");

    public static final List<String> MATERIAL_ORDER = List.of(
            "minecraft:iron", "minecraft:copper", "minecraft:gold", "minecraft:lapis", "minecraft:emerald",
            "minecraft:diamond", "minecraft:netherite", "minecraft:redstone", "minecraft:amethyst",
            "minecraft:quartz");

    public static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    // ---------------------------------------------------------------- preview support (GUI)
    private static boolean previewing;
    private static Profile previewProfile;

    /** While previewing, the LOCAL player is rendered with this profile (and bare slots are filled). */
    public static void beginPreview(Profile p) { previewing = true; previewProfile = p; }
    public static void endPreview() { previewing = false; previewProfile = null; }

    // ---------------------------------------------------------------- stack cache
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    private static Object cacheLevel;

    private static void validateCache() {
        Object lvl = Minecraft.getInstance().level;
        if (lvl != cacheLevel) { // new world/dimension -> registry holders may differ
            CACHE.clear();
            cacheLevel = lvl;
        }
    }

    // ---------------------------------------------------------------- entry point from the mixin
    public static void applyToRenderState(LivingEntity entity, HumanoidRenderState state) {
        if (!(entity instanceof Player player)) return;
        Profile profile = resolve(player);
        if (profile == null) return;
        validateCache();
        state.headEquipment = apply(profile, 0, state.headEquipment);
        state.chestEquipment = apply(profile, 1, state.chestEquipment);
        state.legsEquipment = apply(profile, 2, state.legsEquipment);
        state.feetEquipment = apply(profile, 3, state.feetEquipment);
    }

    /** Which profile (if any) applies to this player on THIS client. */
    public static Profile resolve(Player player) {
        Minecraft mc = Minecraft.getInstance();
        boolean isSelf = mc.player != null && player.getUUID().equals(mc.player.getUUID());
        if (previewing) return isSelf ? previewProfile : null;
        ModConfig cfg = ConfigManager.get();
        if (isSelf) return cfg.self.enabled ? cfg.self : null;
        PlayerEntry entry = cfg.players.get(player.getUUID().toString());
        if (entry != null) {
            if (entry.profile.enabled) return entry.profile;
            if (entry.excludedFromGlobal) return null;
        }
        return cfg.global.enabled ? cfg.global : null;
    }

    /** Returns the stack vanilla should RENDER for this slot. Never mutates {@code actual}. */
    public static ItemStack apply(Profile profile, int slot, ItemStack actual) {
        SlotStyle style = profile.slots[slot];
        switch (style.mode) {
            case HIDDEN:
                return ItemStack.EMPTY;
            case CUSTOM:
                break;
            default:
                return actual;
        }
        boolean fillEmpty = previewing || ConfigManager.get().showOnEmptySlots;
        if (actual.isEmpty() && !fillEmpty) return actual;

        if (style.item == null) { // keep the worn item, only restyle colour/trim
            if (actual.isEmpty()) return actual;
            ItemStack copy = actual.copy();
            if (copy.is(ItemTags.DYEABLE)) copy.set(DataComponents.DYED_COLOR, new DyedItemColor(style.color));
            applyTrim(copy, style);
            return copy;
        }
        return CACHE.computeIfAbsent(style.key(), k -> buildSynthetic(style));
    }

    private static ItemStack buildSynthetic(SlotStyle style) {
        Item item = item(style.item);
        if (item == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        if (stack.is(ItemTags.DYEABLE)) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(style.color));
        applyTrim(stack, style);
        return stack;
    }

    private static void applyTrim(ItemStack stack, SlotStyle style) {
        if (!style.trim) {
            stack.remove(DataComponents.TRIM);
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        Identifier patternId = Identifier.tryParse(style.pattern);
        Identifier materialId = Identifier.tryParse(style.material);
        if (level == null || patternId == null || materialId == null) return;
        Optional<Holder.Reference<TrimPattern>> pattern = level.registryAccess()
                .lookupOrThrow(Registries.TRIM_PATTERN).get(ResourceKey.create(Registries.TRIM_PATTERN, patternId));
        Optional<Holder.Reference<TrimMaterial>> material = level.registryAccess()
                .lookupOrThrow(Registries.TRIM_MATERIAL).get(ResourceKey.create(Registries.TRIM_MATERIAL, materialId));
        if (pattern.isPresent() && material.isPresent()) {
            stack.set(DataComponents.TRIM, new ArmorTrim(material.get(), pattern.get()));
        } else {
            stack.remove(DataComponents.TRIM); // unknown id (e.g. datapack removed): fail safe
        }
    }

    // ---------------------------------------------------------------- lookups for the GUI
    public static Item item(String id) {
        Identifier ident = id == null ? null : Identifier.tryParse(id);
        return ident == null ? null : BuiltInRegistries.ITEM.getOptional(ident).orElse(null);
    }

    public static boolean isDyeable(String id) {
        Item it = item(id);
        return it != null && new ItemStack(it).is(ItemTags.DYEABLE);
    }

    /**
     * Every item that renders as armor in the given slot (vanilla + modded + future vanilla):
     * has an equippable component for that slot with an armor asset. Includes the turtle shell.
     */
    public static List<String> armorItemIds(EquipmentSlot slot) {
        List<String> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.ELYTRA) continue; // wings are drawn by a different layer
            var eq = item.components().get(DataComponents.EQUIPPABLE);
            if (eq == null || eq.slot() != slot || eq.assetId().isEmpty()) continue;
            out.add(BuiltInRegistries.ITEM.getKey(item).toString());
        }
        return out;
    }

    public static Component itemName(String id) {
        Item it = item(id);
        return it == null ? Component.literal(String.valueOf(id)) : new ItemStack(it).getHoverName();
    }

    /** All trim patterns in the current world's registries; vanilla ones first in a fixed order. */
    public static List<String> trimPatternIds() { return collect(Registries.TRIM_PATTERN, PATTERN_ORDER); }

    /** All trim materials in the current world's registries; vanilla ones first in a fixed order. */
    public static List<String> trimMaterialIds() { return collect(Registries.TRIM_MATERIAL, MATERIAL_ORDER); }

    private static <T> List<String> collect(ResourceKey<Registry<T>> key, List<String> preferred) {
        List<String> found = new ArrayList<>();
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            level.registryAccess().lookupOrThrow(key).listElements()
                    .forEach(h -> found.add(h.getRegisteredName()));
        }
        List<String> ordered = new ArrayList<>();
        for (String p : preferred) if (found.remove(p)) ordered.add(p);
        found.sort(String::compareTo);
        ordered.addAll(found);
        return ordered;
    }

    public static Component trimName(String id, boolean pattern) {
        String key = (pattern ? "trim_pattern." : "trim_material.") + id.replace(':', '.');
        if (Language.getInstance().has(key)) return Component.translatable(key);
        String path = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        return Component.literal(path.isEmpty() ? id : path.substring(0, 1).toUpperCase(Locale.ROOT) + path.substring(1));
    }
}
