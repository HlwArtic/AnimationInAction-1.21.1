package com.artic.aia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Reads vanilla item textures (through the active resource packs) as plain ARGB arrays. */
final class Sprites {
    private Sprites() {}

    static final class Img {
        final int w, h;
        final int[] argb;
        Img(int w, int h, int[] argb) { this.w = w; this.h = h; this.argb = argb; }
        int get(int x, int y) { return argb[y * w + x]; }
    }

    private static final Map<String, Img> CACHE = new HashMap<String, Img>();

    static Img read(String itemName, int damage, boolean overlay) {
        String key = itemName + "|" + damage + (overlay ? "|overlay" : "");
        Img hit = CACHE.get(key);
        if (hit != null) return hit;
        Img img = null;
        try {
            String base = LegacyItems.texture(itemName, damage);
            img = load(overlay ? base + "_overlay" : base);
        } catch (Throwable t) {
            AIAConfig.log("sprite not readable for " + key + ": " + t);
        }
        if (img != null) CACHE.put(key, img);
        return img;
    }

    private static Img load(String texture) throws Exception {
        Identifier id = Identifier.of("minecraft", texture.indexOf('/') >= 0 ? "textures/" + texture + ".png" : "textures/item/" + texture + ".png");
        Optional<Resource> res = MinecraftClient.getInstance().getResourceManager().getResource(id);
        if (!res.isPresent()) return null;
        InputStream in = res.get().getInputStream();
        try {
            NativeImage ni = NativeImage.read(in);
            try {
                int w = ni.getWidth(), h = ni.getHeight();
                int[] out = new int[w * h];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int abgr = ni.getColor(x, y);
                        int a = (abgr >>> 24) & 255, b = (abgr >> 16) & 255, g = (abgr >> 8) & 255, r = abgr & 255;
                        out[y * w + x] = (a << 24) | (r << 16) | (g << 8) | b;
                    }
                }
                return new Img(w, h, out);
            } finally {
                ni.close();
            }
        } finally {
            in.close();
        }
    }
}
