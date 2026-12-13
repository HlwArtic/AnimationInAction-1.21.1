package com.artic.aia;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws a player head (8x8x8 cube + the "hat" overlay layer) from a 64x64 / 64x32 skin texture.
 * The cube is shown like a vanilla head item in the GUI (tilted 30 degrees towards the viewer) and then spun
 * around the vertical screen axis, exactly like the 1.8.9 version spun the whole item.
 * y points DOWN here (GUI coordinates), z points towards the viewer.
 */
final class HeadRenderer {
    private HeadRenderer() {}

    private static final float TILT_DEG = 30f;
    private static final float BASE_DEG = 45f;

    private static final class Face {
        final float nx, ny, nz;
        final float[] c;   // 4 corners * (x,y,z) in units of the half-edge (-1 / +1)
        final float[] uv;  // 4 corners * (u,v) in skin pixels (64-wide space), base layer
        Face(float nx, float ny, float nz, float[] c, float[] uv) { this.nx = nx; this.ny = ny; this.nz = nz; this.c = c; this.uv = uv; }
    }

    private static final Face[] FACES = new Face[] {
        // front (+z): skin (8,8)-(16,16)
        new Face(0, 0, 1,
            new float[] { -1,-1, 1,   1,-1, 1,   1, 1, 1,  -1, 1, 1 },
            new float[] {  8, 8,     16, 8,     16,16,      8,16 }),
        // back (-z): skin (24,8)-(32,16)
        new Face(0, 0, -1,
            new float[] {  1,-1,-1,  -1,-1,-1,  -1, 1,-1,   1, 1,-1 },
            new float[] { 24, 8,     32, 8,     32,16,     24,16 }),
        // -x side: skin (0,8)-(8,16), u grows towards the front (+z)
        new Face(-1, 0, 0,
            new float[] { -1,-1,-1,  -1,-1, 1,  -1, 1, 1,  -1, 1,-1 },
            new float[] {  0, 8,      8, 8,      8,16,      0,16 }),
        // +x side: skin (16,8)-(24,16), u grows towards the back (-z)
        new Face(1, 0, 0,
            new float[] {  1,-1, 1,   1,-1,-1,   1, 1,-1,   1, 1, 1 },
            new float[] { 16, 8,     24, 8,     24,16,     16,16 }),
        // top (-y): skin (8,0)-(16,8), v=8 at the front edge
        new Face(0, -1, 0,
            new float[] { -1,-1,-1,   1,-1,-1,   1,-1, 1,  -1,-1, 1 },
            new float[] {  8, 0,     16, 0,     16, 8,      8, 8 }),
        // bottom (+y): skin (16,0)-(24,8)
        new Face(0, 1, 0,
            new float[] { -1, 1, 1,   1, 1, 1,   1, 1,-1,  -1, 1,-1 },
            new float[] { 16, 0,     24, 0,     24, 8,     16, 8 }),
    };

    private static float shade(float d) {
        d = Math.max(0f, d);
        return 0.50f + 0.50f * Math.min(1f, d / 0.8f);
    }

    /** edge = on-screen edge length of the 8x8x8 head in GUI pixels (8 px = a normal item slot). */
    static void draw(DrawContext ctx, HeadTextures.Tex tex, float cx, float cy, float edge, float spinDeg) {
        ctx.draw();

        Quaternionf q = new Quaternionf()
            .rotateY((float) Math.toRadians(spinDeg))
            .rotateX((float) Math.toRadians(-TILT_DEG))
            .rotateY((float) Math.toRadians(BASE_DEG));

        final float lx = -0.42f, ly = -0.55f, lz = 0.72f;
        float[] shades = new float[FACES.length];
        Vector3f n = new Vector3f();
        for (int i = 0; i < FACES.length; i++) {
            n.set(FACES[i].nx, FACES[i].ny, FACES[i].nz);
            q.transform(n);
            shades[i] = shade(n.x * lx + n.y * ly + n.z * lz);
        }

        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, tex.id);
        RenderSystem.disableCull();
        Gfx.normalBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        Gfx.clearDepth();

        MatrixStack ms = ctx.getMatrices();
        ms.push();
        ms.translate(cx, cy, 0f);
        ms.multiply(q);
        Matrix4f m = ms.peek().getPositionMatrix();

        float h = edge * 0.5f;
        float hh = h * (8.5f / 8f);
        float uScale = 1f / 64f;
        float vScale = 1f / (64f * tex.h / tex.w);

        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (int layer = 0; layer < 2; layer++) {
            float half = layer == 0 ? h : hh;
            float uOff = layer == 0 ? 0f : 32f;
            for (int i = 0; i < FACES.length; i++) {
                Face f = FACES[i];
                int col = (int) (255f * shades[i]);
                for (int k = 0; k < 4; k++) {
                    bb.vertex(m, f.c[k * 3] * half, f.c[k * 3 + 1] * half, f.c[k * 3 + 2] * half)
                      .texture((f.uv[k * 2] + uOff) * uScale, f.uv[k * 2 + 1] * vScale)
                      .color(col, col, col, 255);
                }
            }
        }
        Gfx.draw(bb);
        ms.pop();

        Gfx.clearDepth();
        RenderSystem.enableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }
}
