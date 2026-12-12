package dev.relicforge.listener;

import dev.relicforge.RelicItems;
import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.List;

/**
 * Guards crafting (relics can't be used as vanilla ingredients, claimed relics
 * can't be re-crafted) and plays the big announcement when a Shrine Core is forged.
 */
public final class CraftListener implements Listener {

    private final RelicforgePlugin plugin;
    private final MiniMessage mini = MiniMessage.miniMessage();

    public CraftListener(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        CraftingInventory inv = event.getInventory();
        if (!allowed(inv.getMatrix(), event.getRecipe(), inv.getResult())) inv.setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        CraftingInventory inv = event.getInventory();
        if (!allowed(inv.getMatrix(), event.getRecipe(), inv.getResult())) {
            event.setCancelled(true);
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) return;
        RelicItems.Kind kind = plugin.items().kindOf(inv.getResult());
        if (kind == RelicItems.Kind.SHRINE_CORE && plugin.getConfig().getBoolean("announcements.shrine-crafted.enabled", true)) {
            announceShrine(player);
        } else if (kind == RelicItems.Kind.DORMANT && plugin.getConfig().getBoolean("announcements.relic-crafted.enabled", true)) {
            RelicType type = plugin.items().relicOf(inv.getResult());
            if (type != null) announceRelic(player, type);
        }
    }

    private boolean allowed(ItemStack[] matrix, Recipe recipe, ItemStack result) {
        boolean ours = recipe instanceof Keyed keyed && plugin.recipes().isOurs(keyed.getKey());
        for (ItemStack item : matrix) {
            RelicItems.Kind kind = plugin.items().kindOf(item);
            if (kind == null) continue;
            // Finished relics, dormant relics and shrine cores are never crafting ingredients.
            if (kind != RelicItems.Kind.RELIC_CORE) return false;
            // Relic Cores only go into Relicforge recipes.
            if (!ours) return false;
        }
        RelicType dormant = plugin.items().dormantRelic(result);
        if (dormant != null && plugin.isUnique(dormant)
                && (plugin.data().isClaimed(dormant) || plugin.shrines().isRelicInRitual(dormant))) {
            return false;
        }
        return true;
    }

    // --------------------------------------------------------------- shrine

    private void announceShrine(Player crafter) {
        List<String> lines = plugin.getConfig().getStringList("announcements.shrine-crafted.message");
        for (String line : lines) {
            Component msg = mini.deserialize(line, Placeholder.unparsed("player", crafter.getName()));
            plugin.getServer().broadcast(msg);
        }

        crafter.showTitle(Title.title(
                mini.deserialize(plugin.getConfig().getString("announcements.shrine-crafted.title",
                        "<gradient:#E9D7FF:#9B5CFF><bold>SHRINE FORGED</bold></gradient>")),
                mini.deserialize(plugin.getConfig().getString("announcements.shrine-crafted.subtitle",
                        "<gray>The relics have felt your call</gray>")),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(900))));

        // Burst of particles around the crafter.
        World w = crafter.getWorld();
        Location at = crafter.getLocation().add(0, 1, 0);
        w.spawnParticle(Particle.END_ROD, at, 60, 0.6, 1.0, 0.6, 0.12);
        w.spawnParticle(Particle.REVERSE_PORTAL, at, 80, 0.6, 1.0, 0.6, 0.08);
        w.spawnParticle(Particle.ENCHANT, at.clone().add(0, 0.5, 0), 120, 0.8, 0.8, 0.8, 1.2);

        // Sound sequence for everyone: a deep boom, a rising chime arpeggio, then a resonant hum.
        boolean global = plugin.getConfig().getBoolean("announcements.shrine-crafted.sound-for-everyone", true);
        List<Player> listeners = global ? List.copyOf(plugin.getServer().getOnlinePlayers()) : List.of(crafter);
        for (Player p : listeners) {
            p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_FRAME_FILL, 1f, 0.5f);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.9f, 1.4f);
        }
        float[] notes = {0.6f, 0.75f, 0.9f, 1.2f, 1.5f};
        new BukkitRunnable() {
            int i = 0;
            @Override
            public void run() {
                if (i < notes.length) {
                    for (Player p : listeners) {
                        if (p.isOnline()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, notes[i]);
                    }
                    i++;
                    return;
                }
                for (Player p : listeners) {
                    if (!p.isOnline()) continue;
                    p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 0.7f);
                    p.playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.8f, 1.2f);
                }
                cancel();
            }
        }.runTaskTimer(plugin, 8L, 3L);
    }

    // --------------------------------------------------------------- relics

    private void announceRelic(Player crafter, RelicType type) {
        String hex = String.format("#%06X", type.color().value());
        for (String line : plugin.getConfig().getStringList("announcements.relic-crafted.message")) {
            Component msg = mini.deserialize(line.replace("<relic_color>", "<" + hex + ">"),
                    Placeholder.unparsed("player", crafter.getName()),
                    Placeholder.unparsed("relic", type.displayName()));
            plugin.getServer().broadcast(msg);
        }
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.6f);
        }
        crafter.playSound(crafter.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 0.8f);
        crafter.sendActionBar(Component.text("Take it to a Shrine to awaken it.", NamedTextColor.GRAY));
    }
}
