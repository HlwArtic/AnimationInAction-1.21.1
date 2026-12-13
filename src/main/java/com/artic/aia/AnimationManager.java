package com.artic.aia;

import com.mojang.authlib.properties.Property;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Formatting;

import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;

public class AnimationManager {
    public static final AnimationManager INSTANCE = new AnimationManager();
    private static final int MAX_WAIT_TICKS = 10;

    private static class Pending {
        final DropEntry entry;
        final String name;
        final Rarity rarity;
        int age;
        Pending(DropEntry e, String n, Rarity r) { entry = e; name = n; rarity = r; }
    }

    private final LinkedList<Pending> pending = new LinkedList<Pending>();
    private final LinkedList<DropAnimation> queue = new LinkedList<DropAnimation>();
    private DropAnimation current;
    private int warmIdx, warmTick;

    public void submit(DropEntry entry, String name, Rarity rarity, boolean immediate) {
        Pending p = new Pending(entry, name, rarity);
        if (!immediate && entry.preferInventory) pending.add(p);
        else enqueue(build(p));
    }

    private void enqueue(DropAnimation a) {
        if (queue.size() >= Math.max(1, AIAConfig.queueLimit)) return;
        queue.add(a);
    }

    private DropAnimation build(Pending p) {
        DropEntry e = p.entry;
        ItemLook look = e.look;
        Visual visual = null;
        if (e.preferInventory) {
            ItemStack st = findInInventory(p);
            if (st != null) visual = fromStack(st);
        }
        if (visual == null) {
            if (look.mode() == ItemLook.Mode.VOXEL) {
                VoxelModel vox = VoxelModel.get(look);
                visual = vox != null ? Visual.voxel(vox) : Visual.item(look.fallbackStack());
            } else {
                visual = Visual.head(look.headKey());
            }
        }
        return new DropAnimation(e, p.name, p.rarity, visual);
    }

    /** A player-head stack becomes a custom head (its own skin texture); anything else is drawn as the 3D item. */
    private static Visual fromStack(ItemStack st) {
        if (st.isOf(Items.PLAYER_HEAD)) {
            String key = headKeyOf(st);
            if (key != null) {
                HeadTextures.warm(key);
                return Visual.head(key);
            }
        }
        ItemStack one = st.copy();
        one.setCount(1);
        return Visual.item(one);
    }

    private static String headKeyOf(ItemStack st) {
        try {
            ProfileComponent profile = st.get(DataComponentTypes.PROFILE);
            if (profile == null) return null;
            Collection<Property> props = profile.properties().get("textures");
            if (props == null) return null;
            for (Property pr : props) {
                String value = propertyValue(pr);
                if (value == null || value.isEmpty()) continue;
                String url = ItemLook.urlFromValue(value);
                if (url != null) return "url:" + url;
            }
        } catch (Throwable t) {
            AIAConfig.log("could not read head texture from inventory stack: " + t);
        }
        return null;
    }

    /** authlib changed Property from getters to a record between versions; support both. */
    private static String propertyValue(Property p) {
        try {
            return (String) p.getClass().getMethod("value").invoke(p);
        } catch (Throwable a) {
            try {
                return (String) p.getClass().getMethod("getValue").invoke(p);
            } catch (Throwable b) {
                return null;
            }
        }
    }

    public void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            pending.clear();
            queue.clear();
            current = null;
            warmIdx = 0;
            return;
        }

        if ((++warmTick & 1) == 0 && warmIdx < DropCatalog.ALL.size()) {
            DropEntry d = DropCatalog.ALL.get(warmIdx++);
            if (d.enabled && d.look.headKey() != null) HeadTextures.warm(d.look.headKey());
        }

        for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            p.age++;
            if (findInInventory(p) != null || p.age >= MAX_WAIT_TICKS) {
                it.remove();
                enqueue(build(p));
            }
        }

        if (current != null && current.finished(System.currentTimeMillis())) current = null;
        if (current == null && !queue.isEmpty()) {
            current = queue.poll();
            SoundPlayer.play(current.rarity);
        }
    }

    /** Called from the HUD callback and from the after-render screen callback. */
    public void draw(DrawContext ctx, int w, int h) {
        DropAnimation a = current;
        if (a == null) return;
        if (a.finished(System.currentTimeMillis())) return;
        a.render(ctx, w, h);
    }

    private static String strip(String s) {
        String r = Formatting.strip(s);
        return r == null ? "" : r.trim();
    }

    private ItemStack findInInventory(Pending p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return null;
        String want = p.name.toLowerCase();
        boolean usePattern = p.entry.pattern != null && !p.entry.generic;
        for (ItemStack st : mc.player.getInventory().main) {
            if (st == null || st.isEmpty()) continue;
            String n = strip(st.getName().getString());
            String nl = n.toLowerCase();
            if (nl.equals(want) || (want.length() > 3 && nl.contains(want))) return st.copy();
            if (usePattern && p.entry.pattern.matcher(n).find()) return st.copy();
        }
        return null;
    }
}
