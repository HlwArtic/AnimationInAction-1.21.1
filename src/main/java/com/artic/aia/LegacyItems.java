package com.artic.aia;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Translates the 1.8.9 item names + damage values used in drops.tsv ("minecraft:fish|1") into
 * the matching 1.21.1 item id and item-texture name.
 */
final class LegacyItems {
    private LegacyItems() {}

    private static final class Spec {
        final String item;
        final String texture;
        Spec(String item, String texture) { this.item = item; this.texture = texture; }
    }

    private static final Map<String, Spec> MAP = new HashMap<String, Spec>();
    private static void put(String legacyKey, String item, String texture) { MAP.put(legacyKey, new Spec(item, texture)); }

    static {
        put("quartz|0", "quartz", "quartz");
        put("ghast_tear|0", "ghast_tear", "ghast_tear");
        put("rotten_flesh|0", "rotten_flesh", "rotten_flesh");
        put("fish|0", "cod", "cod");
        put("fish|1", "salmon", "salmon");
        put("dye|5", "purple_dye", "purple_dye");
        put("stick|0", "stick", "stick");
        put("blaze_rod|0", "blaze_rod", "blaze_rod");
        put("fishing_rod|0", "fishing_rod", "fishing_rod");
        put("enchanted_book|0", "enchanted_book", "enchanted_book");
        put("iron_sword|0", "iron_sword", "iron_sword");
        put("stone_sword|0", "stone_sword", "stone_sword");
        put("diamond_sword|0", "diamond_sword", "diamond_sword");
        put("golden_sword|0", "golden_sword", "golden_sword");
        put("leather_chestplate|0", "leather_chestplate", "leather_chestplate");
        put("leather_leggings|0", "leather_leggings", "leather_leggings");
        put("leather_boots|0", "leather_boots", "leather_boots");
        put("bow|0", "bow", "bow");
        put("diamond_horse_armor|0", "diamond_horse_armor", "diamond_horse_armor");
        put("ender_eye|0", "ender_eye", "ender_eye");
        put("firework_charge|0", "firework_star", "firework_star");
        put("lead|0", "lead", "lead");
        put("writable_book|0", "writable_book", "writable_book");
        put("diamond|0", "diamond", "diamond");
        put("paper|0", "paper", "paper");
        put("golden_shovel|0", "golden_shovel", "golden_shovel");
        put("dye|12", "light_blue_dye", "light_blue_dye");
        put("dye|1", "red_dye", "red_dye");
        // flowers have no item texture in 1.21: the block texture is used (a path with "/" is relative to textures/)
        put("red_flower|3", "azure_bluet", "block/azure_bluet");
        // 1.8.9 skull damage 1 = wither skeleton skull; it has no flat sprite, so it is drawn as the vanilla 3D item
        put("skull|1", "wither_skeleton_skull", "wither_skeleton_skull");
        // 1.8.9 "spawn_egg" with damage 96 = mooshroom; 1.21.1 draws every egg from spawn_egg + spawn_egg_overlay (both tinted)
        put("spawn_egg|96", "mooshroom_spawn_egg", "spawn_egg");
    }

    private static String strip(String name) {
        if (name == null) return "stick";
        return name.startsWith("minecraft:") ? name.substring(10) : name;
    }

    private static Spec spec(String itemName, int damage) {
        String n = strip(itemName);
        Spec s = MAP.get(n + "|" + damage);
        if (s == null) s = MAP.get(n + "|0");
        if (s == null) s = new Spec(n, n);
        return s;
    }

    /** Name of the texture under assets/minecraft/textures/item/ (without ".png"). */
    static String texture(String itemName, int damage) {
        return spec(itemName, damage).texture;
    }

    static Item item(String itemName, int damage) {
        return itemById(spec(itemName, damage).item);
    }

    static Item itemById(String id) {
        Item it = Registries.ITEM.get(Identifier.of("minecraft", id));
        return it == Items.AIR ? Items.STICK : it;
    }

    static ItemStack stackById(String id) {
        return new ItemStack(itemById(id));
    }

    static ItemStack stack(String itemName, int damage, boolean glint, int tint) {
        ItemStack s = new ItemStack(item(itemName, damage));
        if (tint >= 0 && strip(itemName).startsWith("leather_")) s.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(tint & 0xFFFFFF, false));
        if (glint) s.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        return s;
    }
}
