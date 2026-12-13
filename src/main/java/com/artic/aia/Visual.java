package com.artic.aia;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;

/** Whatever spins in the middle of the animation: a custom head, an extruded sprite, or a plain 3D item. */
abstract class Visual {
    /** s = scale (one "item slot" = 16 * s GUI pixels), angleDeg = spin around the vertical screen axis. */
    abstract void draw(DrawContext ctx, float cx, float cy, float s, float angleDeg);

    static Visual head(String key) { return new Head(key); }
    static Visual voxel(VoxelModel model) { return new Voxel(model); }
    static Visual item(ItemStack stack) { return new Stack(stack); }

    private static final class Head extends Visual {
        private final String key;
        Head(String key) { this.key = key; }
        @Override
        void draw(DrawContext ctx, float cx, float cy, float s, float angleDeg) {
            HeadTextures.Tex t = HeadTextures.get(key);
            if (t == null) t = HeadTextures.placeholder();
            HeadRenderer.draw(ctx, t, cx, cy, 8f * s, angleDeg);
        }
    }

    private static final class Voxel extends Visual {
        private final VoxelModel model;
        Voxel(VoxelModel model) { this.model = model; }
        @Override
        void draw(DrawContext ctx, float cx, float cy, float s, float angleDeg) {
            model.draw(ctx, cx, cy, s, angleDeg);
        }
    }

    private static final class Stack extends Visual {
        private final ItemStack stack;
        Stack(ItemStack stack) { this.stack = stack; }
        @Override
        void draw(DrawContext ctx, float cx, float cy, float s, float angleDeg) {
            if (stack == null || stack.isEmpty()) return;
            ctx.draw();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            Gfx.clearDepth();
            MatrixStack ms = ctx.getMatrices();
            ms.push();
            ms.translate(cx, cy, 0f);
            ms.scale(s, s, s);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angleDeg));
            ms.translate(-8f, -8f, -150f);
            ctx.drawItem(stack, 0, 0);
            ctx.draw();
            ms.pop();
            Gfx.clearDepth();
            RenderSystem.disableDepthTest();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }
}
