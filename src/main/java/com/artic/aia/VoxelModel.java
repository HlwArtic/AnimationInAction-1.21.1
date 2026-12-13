package com.artic.aia;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** A 16x16 item sprite extruded into a thin 3D slab of pixels, spun around the vertical axis. */
final class VoxelModel {
    private static final int N = 16;
    private static final int DEPTH = 3;
    private static final Map<String, VoxelModel> CACHE = new HashMap<String, VoxelModel>();

    private final boolean[][] solid = new boolean[N][N];
    private final int[][] rgb = new int[N][N];

    private VoxelModel() {}

    static VoxelModel get(ItemLook look) {
        String key = look.itemName + "|" + look.damage + "|" + look.tint + "|" + look.overlayTint;
        VoxelModel m = CACHE.get(key);
        if (m != null) return m;
        try {
            m = build(look);
        } catch (Throwable t) {
            AIAConfig.log("voxel model failed for " + key + ": " + t);
        }
        if (m != null) CACHE.put(key, m);
        return m;
    }

    private static VoxelModel build(ItemLook look) {
        Sprites.Img base = Sprites.read(look.itemName, look.damage, false);
        if (base == null) return null;
        Sprites.Img over = (look.tint >= 0 || look.overlayTint >= 0) ? Sprites.read(look.itemName, look.damage, true) : null;
        VoxelModel m = new VoxelModel();
        boolean overlayTint = look.itemName != null && (look.itemName.endsWith("firework_charge") || look.itemName.endsWith("firework_star"));
        boolean any = false;
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                int c = base.get(Math.min(base.w - 1, (int) ((x + 0.5f) * base.w / N)),
                                 Math.min(base.h - 1, (int) ((y + 0.5f) * base.h / N)));
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                boolean on = ((c >>> 24) & 255) >= 128;
                if (look.tint >= 0 && !overlayTint) {
                    r = r * ((look.tint >> 16) & 255) / 255;
                    g = g * ((look.tint >> 8) & 255) / 255;
                    b = b * (look.tint & 255) / 255;
                }
                if (over != null) {
                    int oc = over.get(Math.min(over.w - 1, (int) ((x + 0.5f) * over.w / N)),
                                      Math.min(over.h - 1, (int) ((y + 0.5f) * over.h / N)));
                    if (((oc >>> 24) & 255) >= 128) {
                        r = (oc >> 16) & 255;
                        g = (oc >> 8) & 255;
                        b = oc & 255;
                        int ot = look.overlayTint >= 0 ? look.overlayTint : (overlayTint ? look.tint : -1);
                        if (ot >= 0) {
                            r = r * ((ot >> 16) & 255) / 255;
                            g = g * ((ot >> 8) & 255) / 255;
                            b = b * (ot & 255) / 255;
                        }
                        on = true;
                    }
                }
                m.solid[x][y] = on;
                m.rgb[x][y] = (r << 16) | (g << 8) | b;
                any |= on;
            }
        }
        return any ? m : null;
    }

    private static float shade(float d) {
        d = Math.max(0f, d);
        return 0.50f + 0.50f * Math.min(1f, d / 0.8f);
    }

    void draw(DrawContext ctx, float cx, float cy, float s, float angleDeg) {
        ctx.draw();
        double rad = Math.toRadians(angleDeg);
        float cs = (float) Math.cos(rad), sn = (float) Math.sin(rad);
        final float lx = -0.42f, ly = -0.55f, lz = 0.72f;
        float bLeft = shade(-cs * lx + sn * lz);
        float bRight = shade(cs * lx - sn * lz);
        float bTop = shade(-ly);
        float bBottom = shade(ly);
        float bFront = shade(sn * lx + cs * lz);
        float bBack = shade(-sn * lx - cs * lz);

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableCull();
        Gfx.normalBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        Gfx.clearDepth();

        MatrixStack ms = ctx.getMatrices();
        ms.push();
        ms.translate(cx, cy, 0f);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angleDeg));
        Matrix4f m = ms.peek().getPositionMatrix();

        float x0 = -N * 0.5f * s, y0 = -N * 0.5f * s, zh = DEPTH * 0.5f * s;
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        for (int py = 0; py < N; py++) {
            for (int px = 0; px < N; px++) {
                if (!solid[px][py]) continue;
                int c = rgb[px][py];
                float X0 = x0 + px * s, X1 = X0 + s, Y0 = y0 + py * s, Y1 = Y0 + s;
                quad(bb, m, X0, Y0, zh, X0, Y1, zh, X1, Y1, zh, X1, Y0, zh, c, bFront);
                quad(bb, m, X1, Y0, -zh, X1, Y1, -zh, X0, Y1, -zh, X0, Y0, -zh, c, bBack);
                if (px == 0 || !solid[px - 1][py]) quad(bb, m, X0, Y0, -zh, X0, Y1, -zh, X0, Y1, zh, X0, Y0, zh, c, bLeft);
                if (px == N - 1 || !solid[px + 1][py]) quad(bb, m, X1, Y0, zh, X1, Y1, zh, X1, Y1, -zh, X1, Y0, -zh, c, bRight);
                if (py == 0 || !solid[px][py - 1]) quad(bb, m, X0, Y0, zh, X1, Y0, zh, X1, Y0, -zh, X0, Y0, -zh, c, bTop);
                if (py == N - 1 || !solid[px][py + 1]) quad(bb, m, X0, Y1, -zh, X1, Y1, -zh, X1, Y1, zh, X0, Y1, zh, c, bBottom);
            }
        }
        Gfx.draw(bb);
        ms.pop();

        Gfx.clearDepth();
        RenderSystem.enableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static void quad(BufferBuilder bb, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int rgb, float b) {
        int r = (int) (((rgb >> 16) & 255) * b), g = (int) (((rgb >> 8) & 255) * b), bl = (int) ((rgb & 255) * b);
        bb.vertex(m, ax, ay, az).color(r, g, bl, 255);
        bb.vertex(m, bx, by, bz).color(r, g, bl, 255);
        bb.vertex(m, cx, cy, cz).color(r, g, bl, 255);
        bb.vertex(m, dx, dy, dz).color(r, g, bl, 255);
    }
}
