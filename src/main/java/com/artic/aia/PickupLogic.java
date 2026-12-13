package com.artic.aia;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides when a rise in the number of a flagged item in the inventory is a real drop.
 * Pure logic (no Minecraft types) so it can be unit-tested.
 *
 * An increase only counts when
 *  - no screen is open (taking items out of chests / bazaar / auction / trades / crafting all happen inside a screen),
 *  - it is not within a short quiet period after joining a world, after a screen closed, or after /pickupstash,
 *  - it is not the player simply picking up what they just threw or used a moment ago.
 */
final class PickupLogic {
    static final long JOIN_QUIET_MS = 5000L;
    static final long SCREEN_QUIET_MS = 1500L;
    static final long RETURN_WINDOW_MS = 4000L;

    private Map<String, Integer> last;
    private Object world;
    private long quietUntil;
    private final Map<String, Integer> returned = new HashMap<String, Integer>();
    private final Map<String, Long> returnedAt = new HashMap<String, Long>();

    void reset() {
        last = null;
        world = null;
        returned.clear();
        returnedAt.clear();
    }

    void quiet(long now, long ms) {
        quietUntil = Math.max(quietUntil, now + ms);
    }

    /** @return ids of items that just dropped into the inventory (each id at most once per call) */
    List<String> update(Map<String, Integer> counts, boolean screenOpen, long now, Object worldToken) {
        List<String> out = new ArrayList<String>();
        if (last == null || worldToken != world) {
            world = worldToken;
            last = new HashMap<String, Integer>(counts);
            returned.clear();
            returnedAt.clear();
            quietUntil = now + JOIN_QUIET_MS;
            return out;
        }
        if (screenOpen) {
            last = new HashMap<String, Integer>(counts);
            quiet(now, SCREEN_QUIET_MS);
            return out;
        }
        if (now < quietUntil) {
            last = new HashMap<String, Integer>(counts);
            return out;
        }
        Set<String> ids = new LinkedHashSet<String>(counts.keySet());
        ids.addAll(last.keySet());
        for (String id : ids) {
            Integer cur = counts.get(id), prev = last.get(id);
            int delta = (cur == null ? 0 : cur.intValue()) - (prev == null ? 0 : prev.intValue());
            Long at = returnedAt.get(id);
            if (at != null && now - at.longValue() > RETURN_WINDOW_MS) {
                returned.remove(id);
                returnedAt.remove(id);
            }
            if (delta < 0) {
                Integer r = returned.get(id);
                returned.put(id, (r == null ? 0 : r.intValue()) - delta);
                returnedAt.put(id, now);
            } else if (delta > 0) {
                Integer r = returned.get(id);
                int credit = r == null ? 0 : r.intValue();
                int used = Math.min(credit, delta);
                if (used > 0) returned.put(id, credit - used);
                if (delta - used > 0) out.add(id);
            }
        }
        last = new HashMap<String, Integer>(counts);
        return out;
    }
}
