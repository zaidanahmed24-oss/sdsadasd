package dev.relicforge.listener;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Right-click = ability 1, sneak + right-click = ability 2. */
public final class AbilityListener implements Listener {

    private final RelicforgePlugin plugin;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    public AbilityListener(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        RelicType type = plugin.items().awakenedRelic(player.getInventory().getItemInMainHand());
        if (type == null || !type.isWeapon()) return;

        Block clicked = event.getClickedBlock();
        if (clicked != null) {
            // Let the Shrine listener handle Shrine Cores.
            if (plugin.data().isShrine(clicked.getLocation())) return;
            // Let players open doors, chests and so on unless they are sneaking.
            if (!player.isSneaking() && clicked.getType().isInteractable()) return;
        }

        event.setCancelled(true); // stops trident charging, hoe tilling, etc.

        // Some clients send two interact packets for one click; ignore the duplicate.
        long now = System.currentTimeMillis();
        Long previous = lastUse.get(player.getUniqueId());
        if (previous != null && now - previous < 150) return;
        lastUse.put(player.getUniqueId(), now);

        plugin.weapons().use(player, player.isSneaking() ? 2 : 1);
    }

    public void forget(Player player) {
        lastUse.remove(player.getUniqueId());
    }
}
