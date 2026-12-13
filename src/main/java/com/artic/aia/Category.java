package com.artic.aia;

import net.minecraft.item.ItemStack;

public enum Category {
    GENERAL("General", "snowball"),
    REVENANT("Revenant Slayer", "rotten_flesh"),
    SVEN("Sven Slayer", "bone"),
    TARANTULA("Tarantula Slayer", "spider_eye"),
    ENDERMAN("Ender Slayer", "ender_pearl"),
    DEMONLORD("Inferno Slayer", "blaze_rod"),
    DIANA("Diana", "emerald"),
    DUNGEONS("Dungeon Chests", "wither_skeleton_skull"),
    DRAGONS("Dragons", "dragon_head"),
    FISHING("Fishing", "fishing_rod"),
    FARMING("Farming", "diamond_hoe"),
    MINING("Mining", "diamond_pickaxe"),
    DYES("Dyes", "light_blue_dye"),
    PETS("Pets", "lead"),
    MISC("Misc", "nether_star");

    public final String title;
    private final String iconItem;
    private ItemStack icon;

    Category(String title, String iconItem) {
        this.title = title;
        this.iconItem = iconItem;
    }

    public ItemStack icon() {
        if (icon == null) icon = LegacyItems.stackById(iconItem);
        return icon;
    }
}
