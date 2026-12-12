package dev.relicforge.listener;

import dev.relicforge.RelicItems;
import dev.relicforge.RelicforgePlugin;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.ItemStack;

/** Keeps relics intact: no anvils, grindstones or smithing, and dropped relics never despawn or burn. */
public final class ProtectionListener implements Listener {

    private final RelicforgePlugin plugin;

    public ProtectionListener(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    private boolean anyRelic(ItemStack... items) {
        for (ItemStack item : items) {
            RelicItems.Kind kind = plugin.items().kindOf(item);
            if (kind == RelicItems.Kind.AWAKENED || kind == RelicItems.Kind.DORMANT) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        if (plugin.getConfig().getBoolean("protection.allow-anvil", false)) return;
        if (anyRelic(event.getInventory().getContents())) event.setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGrindstone(PrepareGrindstoneEvent event) {
        if (anyRelic(event.getInventory().getContents())) event.setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSmithing(PrepareSmithingEvent event) {
        if (anyRelic(event.getInventory().getContents())) event.setResult(null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item entity = event.getEntity();
        RelicItems.Kind kind = plugin.items().kindOf(entity.getItemStack());
        if (kind == RelicItems.Kind.AWAKENED || kind == RelicItems.Kind.DORMANT) {
            entity.setUnlimitedLifetime(true);
            entity.setInvulnerable(true);
            entity.setGlowing(plugin.getConfig().getBoolean("protection.dropped-relics-glow", true));
        }
    }

    // Frozen Tomb ice: breakable, but never drops anything and never gets blown up into loot.
    @EventHandler(ignoreCancelled = true)
    public void onBreakTemp(BlockBreakEvent event) {
        if (plugin.tempBlocks().isTemp(event.getBlock())) event.setDropItems(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> plugin.tempBlocks().isTemp(b));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> plugin.tempBlocks().isTemp(b));
    }
}
