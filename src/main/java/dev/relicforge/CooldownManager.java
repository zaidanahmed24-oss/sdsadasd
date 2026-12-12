package dev.relicforge;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tracks ability cooldowns per player, per relic, per ability slot (1 or 2). */
public final class CooldownManager {

    private final RelicforgePlugin plugin;
    private final Map<UUID, Map<String, Long>> expiries = new HashMap<>();

    public CooldownManager(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    /** Configured cooldown in seconds, before any set-bonus reduction. */
    public int baseCooldown(RelicType type, int slot) {
        int fallback = slot == 1 ? type.defaultCooldown1() : type.defaultCooldown2();
        return plugin.getConfig().getInt("relics." + type.id() + ".ability" + slot + "-cooldown", fallback);
    }

    /** Seconds remaining (rounded up), or 0 if ready. */
    public int remaining(Player player, RelicType type, int slot) {
        Map<String, Long> map = expiries.get(player.getUniqueId());
        if (map == null) return 0;
        Long until = map.get(key(type, slot));
        if (until == null) return 0;
        long left = until - System.currentTimeMillis();
        return left <= 0 ? 0 : (int) Math.ceil(left / 1000.0);
    }

    public void start(Player player, RelicType type, int slot) {
        double seconds = baseCooldown(type, slot);
        if (plugin.armor().hasFullSet(player)) {
            seconds *= 1.0 - plugin.getConfig().getDouble("armor.set-cooldown-reduction", 0.15);
        }
        expiries.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>())
                .put(key(type, slot), System.currentTimeMillis() + (long) (seconds * 1000));
    }

    /** Lets an ability refund its own cooldown (for example Rift Mark's second use). */
    public void reset(Player player, RelicType type, int slot) {
        Map<String, Long> map = expiries.get(player.getUniqueId());
        if (map != null) map.remove(key(type, slot));
    }

    public void clear(Player player) {
        expiries.remove(player.getUniqueId());
    }

    private static String key(RelicType type, int slot) {
        return type.id() + ":" + slot;
    }
}
