package com.artic.aia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Triggers drop animations for items flagged "pickup" in drops.tsv (e.g. Summoning Eye, Emperor's Skull, Dark Candy)
 * by watching your inventory. Their chat lines (if any) are ignored while the pickup detection setting is on. See {@link PickupLogic} for what counts as a real drop.
 */
public final class PickupDetector {
    private final PickupLogic logic = new PickupLogic();
    private final Map<String, ItemStack> sample = new HashMap<String, ItemStack>();

    /** Ignore inventory changes for a while (used for /pickupstash, which fills the inventory with no screen). */
    public void suppress(long ms) {
        logic.quiet(System.currentTimeMillis(), ms);
    }

    public void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || !AIAConfig.pickupDetect || !AIAConfig.master || DropCatalog.PICKUP.isEmpty()) {
            logic.reset();
            return;
        }
        Map<String, Integer> counts = new HashMap<String, Integer>();
        sample.clear();
        for (ItemStack st : mc.player.getInventory().main) {
            if (st == null || st.isEmpty()) continue;
            String n = strip(st.getName().getString());
            if (n.isEmpty()) continue;
            for (DropEntry d : DropCatalog.PICKUP) {
                if (d.pattern != null && d.pattern.matcher(n).find()) {
                    Integer old = counts.get(d.id);
                    counts.put(d.id, (old == null ? 0 : old.intValue()) + st.getCount());
                    if (!sample.containsKey(d.id)) sample.put(d.id, st);
                    break;
                }
            }
        }
        List<String> hits = logic.update(counts, mc.currentScreen != null, System.currentTimeMillis(), mc.world);
        for (String id : hits) trigger(id);
    }

    private void trigger(String id) {
        DropEntry d = DropCatalog.byId(id);
        ItemStack st = sample.get(id);
        if (d == null || st == null || !d.enabled) return;
        String stripped = strip(st.getName().getString());
        String name = ChatDetector.displayName(d, stripped);
        Rarity rarity = d.override;
        if (rarity == null && !d.fixedRarity) rarity = ChatDetector.rarityOf(ChatText.toFormatted(st.getName()), name);
        if (rarity == null) rarity = d.defaultRarity;
        if (AIAConfig.debug) AIAConfig.log("pickup: TRIGGER " + id + " as \"" + name + "\" (" + rarity + ")");
        AnimationManager.INSTANCE.submit(d, name, rarity, false);
    }

    private static String strip(String s) {
        String r = Formatting.strip(s);
        return r == null ? "" : r.trim();
    }
}
