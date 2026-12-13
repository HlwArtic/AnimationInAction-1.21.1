package com.artic.aia;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/** Additive glow / ray / sparkle primitives (screen space, drawn with the current GUI matrix). */
final class Fx {
    private Fx() {}

    private static final double TAU = Math.PI * 2.0;

    static void begin() {
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        Gfx.additive();
    }

    static void end() {
        Gfx.normalBlend();
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static int a255(float a) {
        int v = (int) (a * 255f);
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static void v(BufferBuilder bb, Matrix4f m, double x, double y, int r, int g, int b, int a) {
        bb.vertex(m, (float) x, (float) y, 0f).color(r, g, b, a);
    }

    static void glow(Matrix4f m, float cx, float cy, float r, int rgb, float alpha) {
        if (alpha <= 0.002f || r <= 0f) return;
        int R = (rgb >> 16) & 255, G = (rgb >> 8) & 255, B = rgb & 255;
        int A = a255(alpha);
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        v(bb, m, cx, cy, R, G, B, A);
        int seg = 40;
        for (int i = 0; i <= seg; i++) {
            double ang = i * TAU / seg;
            v(bb, m, cx + Math.cos(ang) * r, cy + Math.sin(ang) * r, R, G, B, 0);
        }
        Gfx.draw(bb);
    }

    static void ring(Matrix4f m, float cx, float cy, float r, float thick, int rgb, float alpha) {
        if (alpha <= 0.002f || r <= 0f) return;
        int R = (rgb >> 16) & 255, G = (rgb >> 8) & 255, B = rgb & 255;
        int A = a255(alpha);
        int seg = 56;
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= seg; i++) {
            double ang = i * TAU / seg;
            double c = Math.cos(ang), s = Math.sin(ang);
            v(bb, m, cx + c * (r - thick), cy + s * (r - thick), R, G, B, 0);
            v(bb, m, cx + c * r, cy + s * r, R, G, B, A);
        }
        Gfx.draw(bb);
        bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= seg; i++) {
            double ang = i * TAU / seg;
            double c = Math.cos(ang), s = Math.sin(ang);
            v(bb, m, cx + c * r, cy + s * r, R, G, B, A);
            v(bb, m, cx + c * (r + thick), cy + s * (r + thick), R, G, B, 0);
        }
        Gfx.draw(bb);
    }

    static BufferBuilder beginTris() {
        return Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
    }

    static void endTris(BufferBuilder bb) {
        Gfx.draw(bb);
    }

    static void wedge(BufferBuilder bb, Matrix4f m, float cx, float cy, float ang, float len, float half,
                      int rgb, float aApex, float aTip) {
        int R = (rgb >> 16) & 255, G = (rgb >> 8) & 255, B = rgb & 255;
        v(bb, m, cx, cy, R, G, B, a255(aApex));
        v(bb, m, cx + Math.cos(ang - half) * len, cy + Math.sin(ang - half) * len, R, G, B, a255(aTip));
        v(bb, m, cx + Math.cos(ang + half) * len, cy + Math.sin(ang + half) * len, R, G, B, a255(aTip));
    }

    static void sparkle(BufferBuilder bb, Matrix4f m, float x, float y, float s, float alpha) {
        int A = a255(alpha);
        int A0 = 0;
        float w = s * 0.14f;
        v(bb, m, x - s, y, 255, 255, 255, A0);
        v(bb, m, x, y - w, 255, 255, 255, A);
        v(bb, m, x + s, y, 255, 255, 255, A0);
        v(bb, m, x - s, y, 255, 255, 255, A0);
        v(bb, m, x + s, y, 255, 255, 255, A0);
        v(bb, m, x, y + w, 255, 255, 255, A);
        v(bb, m, x, y - s, 255, 255, 255, A0);
        v(bb, m, x - w, y, 255, 255, 255, A);
        v(bb, m, x, y + s, 255, 255, 255, A0);
        v(bb, m, x, y - s, 255, 255, 255, A0);
        v(bb, m, x, y + s, 255, 255, 255, A0);
        v(bb, m, x + w, y, 255, 255, 255, A);
    }
}
