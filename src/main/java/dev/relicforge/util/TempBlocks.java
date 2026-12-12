package dev.relicforge.util;

import dev.relicforge.RelicforgePlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.HashMap;
import java.util.Map;

/**
 * Short-lived blocks placed by abilities (Frozen Tomb ice). Only air is ever replaced,
 * and every block is restored to air on expiry or when the plugin shuts down.
 */
public final class TempBlocks {

    private final RelicforgePlugin plugin;
    private final Map<Location, Long> placed = new HashMap<>();

    public TempBlocks(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean place(Block block, Material material, int ticks) {
        if (!block.getType().isAir()) return false;
        block.setType(material, false);
        Location key = block.getLocation();
        long until = System.currentTimeMillis() + ticks * 50L;
        placed.put(key, until);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Long current = placed.get(key);
            if (current != null && current == until) {
                placed.remove(key);
                if (key.getBlock().getType() == material) key.getBlock().setType(Material.AIR, false);
            }
        }, ticks);
        return true;
    }

    public boolean isTemp(Block block) {
        return placed.containsKey(block.getLocation());
    }

    public void clearAll() {
        for (Location loc : placed.keySet()) {
            Block b = loc.getBlock();
            if (b.getType() == Material.PACKED_ICE || b.getType() == Material.BLUE_ICE || b.getType() == Material.ICE) {
                b.setType(Material.AIR, false);
            }
        }
        placed.clear();
    }
}
