package dev.relicforge.armor;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Wardplate piece passives, the Treads double jump, and the Shrinebound set bonus. */
public final class ArmorManager implements Listener {

    private final RelicforgePlugin plugin;
    /** Players we gave allow-flight to (for double jump), so we only ever revoke our own grant. */
    private final Set<UUID> grantedFlight = new HashSet<>();
    private final Map<UUID, Long> doubleJumpReady = new HashMap<>();
    private final Map<UUID, Long> lastStandReady = new HashMap<>();

    public ArmorManager(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean wearing(Player player, RelicType piece) {
        ItemStack item = player.getInventory().getItem(piece.slot());
        return plugin.items().awakenedRelic(item) == piece;
    }

    public boolean hasFullSet(Player player) {
        return wearing(player, RelicType.WARDPLATE_HELM)
                && wearing(player, RelicType.WARDPLATE_CUIRASS)
                && wearing(player, RelicType.WARDPLATE_GREAVES)
                && wearing(player, RelicType.WARDPLATE_TREADS);
    }

    /** Runs every 10 ticks. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (wearing(player, RelicType.WARDPLATE_HELM)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 60, 0, true, false, true));
            }
            if (wearing(player, RelicType.WARDPLATE_GREAVES)) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 40, 0, true, false, true));
            }

            boolean survivalLike = player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
            boolean treads = wearing(player, RelicType.WARDPLATE_TREADS);
            UUID id = player.getUniqueId();
            if (treads && survivalLike) {
                boolean ready = doubleJumpReady.getOrDefault(id, 0L) <= now;
                if (ready && player.isOnGround() && !player.getAllowFlight()) {
                    player.setAllowFlight(true);
                    grantedFlight.add(id);
                }
            } else if (grantedFlight.remove(id) && survivalLike) {
                player.setAllowFlight(false);
                player.setFlying(false);
            }
        }
    }

    // ------------------------------------------------------------- events

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!grantedFlight.contains(player.getUniqueId()) || !event.isFlying()) return;
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) return;

        event.setCancelled(true);
        grantedFlight.remove(player.getUniqueId());
        player.setFlying(false);
        player.setAllowFlight(false);

        Vector dir = player.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() > 1e-6) dir.normalize().multiply(0.55);
        player.setVelocity(dir.setY(0.85));
        player.setFallDistance(0);
        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 15, 0.3, 0.05, 0.3, 0.05);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.8f, 1.3f);
        long cooldown = (long) (plugin.getConfig().getDouble("armor.double-jump-cooldown", 3.0) * 1000);
        doubleJumpReady.put(player.getUniqueId(), System.currentTimeMillis() + cooldown);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && wearing(player, RelicType.WARDPLATE_TREADS)) {
            event.setCancelled(true);
            return;
        }
        if (wearing(player, RelicType.WARDPLATE_CUIRASS)) {
            double reduction = plugin.getConfig().getDouble("armor.cuirass-damage-reduction", 0.12);
            event.setDamage(event.getDamage() * (1.0 - reduction));
        }
    }

    /** Shrinebound: survive a lethal blow once every few minutes. Runs last so it sees the final damage. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethal(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.VOID || cause == EntityDamageEvent.DamageCause.KILL
                || cause == EntityDamageEvent.DamageCause.SUICIDE) return;
        if (event.getFinalDamage() < player.getHealth() + player.getAbsorptionAmount()) return;
        if (!hasFullSet(player)) return;
        // A totem in either hand takes priority; let vanilla handle it.
        PlayerInventory inv = player.getInventory();
        if (inv.getItemInMainHand().getType() == org.bukkit.Material.TOTEM_OF_UNDYING
                || inv.getItemInOffHand().getType() == org.bukkit.Material.TOTEM_OF_UNDYING) return;

        long now = System.currentTimeMillis();
        long readyAt = lastStandReady.getOrDefault(player.getUniqueId(), 0L);
        if (readyAt > now) return;

        event.setCancelled(true);
        player.setHealth(Math.max(player.getHealth(), 4.0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 1, false, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, false, true, true));
        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1, 0), 80, 0.5, 1, 0.5, 0.4);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 1.3f);
        player.sendMessage(plugin.prefix().append(Component.text(
                "Shrinebound! The Wardplate refused to let you fall.", NamedTextColor.GOLD)));

        long cooldown = (long) (plugin.getConfig().getDouble("armor.last-stand-cooldown", 300) * 1000);
        lastStandReady.put(player.getUniqueId(), now + cooldown);
    }

    @EventHandler
    public void onGameMode(PlayerGameModeChangeEvent event) {
        grantedFlight.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (grantedFlight.remove(player.getUniqueId())
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
            player.setAllowFlight(false);
        }
    }

    /** Called on plugin disable so nobody keeps allow-flight after a reload. */
    public void revokeAll() {
        for (UUID id : grantedFlight) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)) {
                p.setAllowFlight(false);
                p.setFlying(false);
            }
        }
        grantedFlight.clear();
    }
}
