package com.artic.aia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads player-head skin textures. Keys are "url:https://textures.minecraft.net/texture/..." (downloaded once,
 * then cached in config/animationinaction/skins) or "file:name" (bundled in the jar under assets/animationinaction/skulls).
 */
final class HeadTextures {
    private HeadTextures() {}

    static final class Tex {
        final Identifier id;
        final int w, h;
        Tex(Identifier id, int w, int h) { this.id = id; this.w = w; this.h = h; }
    }

    private static final class Entry {
        volatile int state; // 0 = loading, 1 = ready, 2 = failed
        volatile Tex tex;
        volatile long failedAt;
    }

    private static final Map<String, Entry> MAP = new ConcurrentHashMap<String, Entry>();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "AIA-head-loader");
        t.setDaemon(true);
        return t;
    });
    private static Tex placeholder;

    /** Returns the ready texture, or null while it is still loading (loading is started on first request). */
    static Tex get(String key) {
        if (key == null) return null;
        Entry e = MAP.get(key);
        if (e == null) {
            e = new Entry();
            Entry prev = MAP.putIfAbsent(key, e);
            if (prev == null) { start(key, e); return null; }
            e = prev;
        }
        if (e.state == 1) return e.tex;
        if (e.state == 2 && System.currentTimeMillis() - e.failedAt > 30000L) {
            e.state = 0;
            start(key, e);
        }
        return null;
    }

    static void warm(String key) { get(key); }

    /** Neutral grey cube texture used while the real skin is not available yet. */
    static Tex placeholder() {
        if (placeholder == null) {
            NativeImageBackedTexture t = new NativeImageBackedTexture(64, 64, true);
            NativeImage img = t.getImage();
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) img.setColor(x, y, 0xFF707070);
            }
            t.upload();
            Identifier id = Identifier.of("animationinaction", "head/placeholder");
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, t);
            placeholder = new Tex(id, 64, 64);
        }
        return placeholder;
    }

    private static void start(final String key, final Entry e) {
        POOL.execute(() -> {
            try {
                final byte[] png = fetch(key);
                MinecraftClient.getInstance().execute(() -> register(key, e, png));
            } catch (Throwable t) {
                AIAConfig.log("head texture failed (" + key + "): " + t);
                e.failedAt = System.currentTimeMillis();
                e.state = 2;
            }
        });
    }

    private static void register(String key, Entry e, byte[] png) {
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(png));
            int w = img.getWidth(), h = img.getHeight();
            if (w < 64 || h < 32) {
                img.close();
                throw new IllegalStateException("unexpected skin size " + w + "x" + h);
            }
            NativeImageBackedTexture tex = new NativeImageBackedTexture(img);
            Identifier id = Identifier.of("animationinaction", "head/" + hash(key));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
            e.tex = new Tex(id, w, h);
            e.state = 1;
        } catch (Throwable t) {
            AIAConfig.log("head texture could not be decoded (" + key + "): " + t);
            e.failedAt = System.currentTimeMillis();
            e.state = 2;
        }
    }

    private static byte[] fetch(String key) throws Exception {
        if (key.startsWith("file:")) {
            InputStream in = HeadTextures.class.getResourceAsStream("/assets/animationinaction/skulls/" + key.substring(5) + ".png");
            if (in == null) throw new IllegalStateException("bundled skull missing");
            try { return readAll(in); } finally { in.close(); }
        }
        if (!key.startsWith("url:")) throw new IllegalStateException("unknown head key");
        String url = key.substring(4);
        if (url.startsWith("http://")) url = "https://" + url.substring(7);

        File cache = new File(new File(AIAConfig.dir, "skins"), hash(key) + ".png");
        if (cache.isFile() && cache.length() > 0) {
            try { return Files.readAllBytes(cache.toPath()); } catch (Exception ignored) {}
        }
        HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "AnimationInAction/1.0");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IllegalStateException("HTTP " + code);
            InputStream in = c.getInputStream();
            byte[] data;
            try { data = readAll(in); } finally { in.close(); }
            try {
                cache.getParentFile().mkdirs();
                FileOutputStream fo = new FileOutputStream(cache);
                try { fo.write(data); } finally { fo.close(); }
            } catch (Exception ignored) {}
            return data;
        } finally {
            c.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > 4 * 1024 * 1024) throw new IllegalStateException("skin too large");
        }
        return out.toByteArray();
    }

    private static String hash(String key) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] d = md.digest(key.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b & 255));
        return sb.toString();
    }
}
