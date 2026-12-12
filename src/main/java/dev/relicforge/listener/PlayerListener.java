package dev.relicforge.listener;

import dev.relicforge.RelicforgePlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerListener implements Listener {

    private final RelicforgePlugin plugin;
    private final AbilityListener abilityListener;

    public PlayerListener(RelicforgePlugin plugin, AbilityListener abilityListener) {
        this.plugin = plugin;
        this.abilityListener = abilityListener;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.recipes().discover(player);
        plugin.shrines().showBars(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.weapons().forget(player);
        abilityListener.forget(player);
        if (!plugin.getConfig().getBoolean("abilities.keep-cooldowns-on-relog", true)) {
            plugin.cooldowns().clear(player);
        }
    }
}
