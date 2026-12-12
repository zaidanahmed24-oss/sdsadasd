package dev.relicforge.listener;

import dev.relicforge.RelicItems;
import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Placing, breaking, protecting and using Shrines. */
public final class ShrineListener implements Listener {

    private final RelicforgePlugin plugin;

    public ShrineListener(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (plugin.items().kindOf(event.getItemInHand()) != RelicItems.Kind.SHRINE_CORE) return;
        Player player = event.getPlayer();
        Location loc = event.getBlockPlaced().getLocation();
        plugin.data().addShrine(loc);
        plugin.shrines().spawnDisplay(loc);
        player.playSound(loc, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 0.8f);

        int h = plugin.shrines().pillarHeight();
        Component msg = plugin.prefix().append(Component.text("Shrine placed! ", NamedTextColor.LIGHT_PURPLE));
        if (h > 0) {
            msg = msg.append(Component.text("Now build 4 pillars, " + h + " " + pretty(plugin.shrines().pillarMaterial().name())
                    + " tall, 2 blocks diagonally from the core (shown in red).", NamedTextColor.GRAY));
        } else {
            msg = msg.append(Component.text("Right-click it with a Dormant Relic to begin an Awakening.", NamedTextColor.GRAY));
        }
        player.sendMessage(msg);
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> plugin.shrines().showMissing(player, plugin.shrines().missingPillars(loc)), 2L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        if (plugin.data().isShrine(block.getLocation())) {
            if (plugin.shrines().hasRitual(block.getLocation())) {
                event.setCancelled(true);
                player.sendMessage(plugin.prefix().append(Component.text(
                        "The Shrine Core is sealed during an Awakening. Break a pillar instead!", NamedTextColor.RED)));
                return;
            }
            event.setDropItems(false);
            plugin.data().removeShrine(block.getLocation());
            plugin.shrines().removeDisplay(block.getLocation());
            if (player.getGameMode() != GameMode.CREATIVE) {
                block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), plugin.items().shrineCore());
            }
            player.sendMessage(plugin.prefix().append(Component.text("Shrine dismantled.", NamedTextColor.GRAY)));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || !plugin.data().isShrine(block.getLocation())) return;
        event.setCancelled(true); // also stops compasses binding to the lodestone
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        RelicType dormant = plugin.items().dormantRelic(hand);
        if (dormant == null) {
            List<Block> missing = plugin.shrines().missingPillars(block.getLocation());
            if (plugin.shrines().hasRitual(block.getLocation())) {
                player.sendMessage(plugin.prefix().append(Component.text("An Awakening is underway here.", NamedTextColor.LIGHT_PURPLE)));
            } else if (missing.isEmpty()) {
                player.sendMessage(plugin.prefix().append(Component.text(
                        "The Shrine is complete. Right-click it with a Dormant Relic to begin an Awakening.", NamedTextColor.GREEN)));
            } else {
                player.sendMessage(plugin.prefix().append(Component.text(
                        "The Shrine is incomplete: " + missing.size() + " pillar block(s) missing (shown in red).", NamedTextColor.RED)));
                plugin.shrines().showMissing(player, missing);
            }
            return;
        }
        if (plugin.shrines().startRitual(player, block.getLocation(), dormant)) {
            hand.setAmount(hand.getAmount() - 1);
        }
    }

    // ---------------------------------------------------------- protection

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::protectedBlock);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::protectedBlock);
    }

    /** Shrine Cores never explode; pillars only resist explosions if configured. */
    private boolean protectedBlock(Block b) {
        if (plugin.data().isShrine(b.getLocation())) return true;
        return plugin.getConfig().getBoolean("shrine.pillars-explosion-proof", false) && plugin.shrines().isPillarBlock(b);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            if (plugin.data().isShrine(b.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            if (plugin.data().isShrine(b.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        plugin.shrines().spawnDisplaysInChunk(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        plugin.shrines().removeDisplaysInChunk(event.getChunk());
    }

    private static String pretty(String materialName) {
        String s = materialName.toLowerCase().replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
