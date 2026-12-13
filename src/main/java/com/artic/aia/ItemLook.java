package com.artic.aia;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** How a catalog entry is drawn: a custom player head (HEAD) or an extruded item sprite (VOXEL). */
public final class ItemLook {

    public enum Mode { HEAD, VOXEL }

    public final String skull;
    public final String custom;
    public final String itemName;
    public final int damage;
    public final boolean glint;
    public final int tint;
    public final int overlayTint;
    private final boolean voxel;
    private final String headKey;
    private ItemStack cached;

    private ItemLook(String skull, String custom, String itemName, int damage, boolean glint, int tint, int overlayTint, boolean voxel) {
        this.skull = skull;
        this.custom = custom;
        this.itemName = itemName;
        this.damage = damage;
        this.glint = glint;
        this.tint = tint;
        this.overlayTint = overlayTint;
        this.voxel = voxel;
        String key = null;
        if (skull != null && !skull.isEmpty()) {
            String url = urlFromValue(skull);
            if (url != null) key = "url:" + url;
        } else if (custom != null && custom.startsWith("file:")) {
            key = custom;
        }
        this.headKey = key;
    }

    public static ItemLook parse(String kind, String data) {
        data = data == null ? "" : data.trim();
        if ("skull".equals(kind)) return new ItemLook(data, null, null, 0, false, -1, -1, false);
        if ("custom".equals(kind)) {
            String item = null;
            int dmg = 0;
            if (data.startsWith("sprite:")) {
                String[] p = data.substring(7).split("\\|");
                item = p[0];
                try { if (p.length > 1) dmg = Integer.parseInt(p[1].trim()); } catch (NumberFormatException ignored) {}
            }
            return new ItemLook(null, data, item, dmg, false, -1, -1, false);
        }
        String[] p = data.split("\\|", -1);
        String name = p.length > 0 && !p[0].isEmpty() ? p[0] : "minecraft:stick";
        int dmg = 0;
        try { if (p.length > 1) dmg = Integer.parseInt(p[1].trim()); } catch (NumberFormatException ignored) {}
        boolean glint = p.length > 2 && "1".equals(p[2].trim());
        int tint = -1;
        try { if (p.length > 3 && !p[3].trim().isEmpty()) tint = Integer.parseInt(p[3].trim(), 16); } catch (NumberFormatException ignored) {}
        int overlayTint = -1;
        try { if (p.length > 4 && !p[4].trim().isEmpty()) overlayTint = Integer.parseInt(p[4].trim(), 16); } catch (NumberFormatException ignored) {}
        return new ItemLook(null, null, name, dmg, glint, tint, overlayTint, true);
    }

    /** Pulls textures.SKIN.url out of the base64 JSON of a skull texture property. */
    public static String urlFromValue(String base64) {
        try {
            String json = new String(Base64.getDecoder().decode(base64.trim()), StandardCharsets.UTF_8);
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String url = o.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
            return url;
        } catch (Throwable t) {
            AIAConfig.log("could not read skull texture url: " + t);
            return null;
        }
    }

    public boolean hasTexture() { return (skull != null && !skull.isEmpty()) || custom != null; }

    /** Key understood by {@link HeadTextures}, or null when this entry has no head texture. */
    public String headKey() { return headKey; }

    public Mode mode() {
        if (voxel) return Mode.VOXEL;
        if (headKey != null) return Mode.HEAD;
        if (itemName != null) return Mode.VOXEL;
        return Mode.HEAD;
    }

    /** A vanilla item stack for VOXEL entries (used as list icon / fallback); null for heads. */
    public ItemStack iconStack() {
        if (mode() == Mode.HEAD) return null;
        if (cached == null) cached = LegacyItems.stack(itemName, damage, glint, tint);
        return cached;
    }

    public ItemStack fallbackStack() {
        ItemStack s = iconStack();
        return s != null ? s : new ItemStack(Items.PLAYER_HEAD);
    }
}
