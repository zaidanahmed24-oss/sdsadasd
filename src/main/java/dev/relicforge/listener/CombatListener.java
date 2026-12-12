package dev.relicforge.listener;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.ability.RelicWeapon;
import dev.relicforge.util.Combat;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Melee passives, Thornwhisper arrows, and owner-damage hooks. */
public final class CombatListener implements Listener {

    private final RelicforgePlugin plugin;

    public CombatListener(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (Combat.isAbilityDamage()) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;

        // Bramble Volley arrows.
        if (event.getDamager() instanceof Arrow arrow
                && arrow.getPersistentDataContainer().has(plugin.weapons().thornwhisper().thornKey, PersistentDataType.BYTE)) {
            if (arrow.getShooter() instanceof Player shooter) {
                if (!Combat.isEnemy(shooter, victim)) {
                    event.setCancelled(true);
                    return;
                }
                victim.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 1, false, true, true));
            }
            return;
        }

        if (!(event.getDamager() instanceof Player attacker)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (plugin.getConfig().getStringList("disabled-worlds").contains(attacker.getWorld().getName())) return;

        RelicWeapon weapon = plugin.weapons().held(attacker);
        if (weapon == null) return;
        if (!plugin.getConfig().getBoolean("relics." + weapon.type().id() + ".enabled", true)) return;
        if (victim instanceof Player target && plugin.data().trusts(attacker.getUniqueId(), target.getUniqueId())) return;
        weapon.onHit(attacker, victim, event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOwnerDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        RelicWeapon weapon = plugin.weapons().held(player);
        if (weapon != null) weapon.onOwnerDamaged(player, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArrowLand(ProjectileHitEvent event) {
        if (event.getEntity() instanceof Arrow arrow
                && arrow.getPersistentDataContainer().has(plugin.weapons().thornwhisper().thornKey, PersistentDataType.BYTE)
                && event.getHitBlock() != null) {
            plugin.getServer().getScheduler().runTask(plugin, arrow::remove);
        }
    }

    /** Relic tridents are melee + ability weapons; never let them be thrown away. */
    @EventHandler(ignoreCancelled = true)
    public void onTridentThrow(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof Trident trident
                && plugin.items().awakenedRelic(trident.getItemStack()) == RelicType.TIDECALLER) {
            event.setCancelled(true);
        }
    }
}
