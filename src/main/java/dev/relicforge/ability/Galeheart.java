package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.util.Combat;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class Galeheart extends RelicWeapon {

    public Galeheart(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.GALEHEART;
    }

    // Featherfall: no fall damage while held.
    @Override
    public void onOwnerDamaged(Player owner, EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            owner.getWorld().spawnParticle(Particle.CLOUD, owner.getLocation(), 12, 0.4, 0.05, 0.4, 0.03);
        }
    }

    // Updraft: launch straight up on a column of wind.
    @Override
    public boolean ability1(Player player) {
        double power = plugin.getConfig().getDouble("relics.galeheart.updraft-power", 1.6);
        Vector v = player.getVelocity();
        player.setVelocity(new Vector(v.getX() * 0.5, power, v.getZ() * 0.5));
        World w = player.getWorld();
        Location feet = player.getLocation();
        w.playSound(feet, Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, 1f);
        w.spawnParticle(Particle.GUST_EMITTER_SMALL, feet, 1);

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks++ > 14 || !player.isOnline()) {
                    cancel();
                    return;
                }
                Location at = player.getLocation();
                at.getWorld().spawnParticle(Particle.CLOUD, at, 4, 0.2, 0.1, 0.2, 0.02);
                at.getWorld().spawnParticle(Particle.SMALL_GUST, at, 1, 0.2, 0.2, 0.2, 0);
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return true;
    }

    // Tempest Ring: blast every nearby enemy away and lift them up.
    @Override
    public boolean ability2(Player player) {
        Location center = player.getLocation();
        World w = center.getWorld();
        w.playSound(center, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.5f, 0.7f);
        w.spawnParticle(Particle.GUST_EMITTER_LARGE, center.clone().add(0, 0.5, 0), 1);
        for (double r = 1; r <= 6; r += 1.25) {
            Combat.particleRing(w, center.clone().add(0, 0.3, 0), r, Particle.GUST, (int) (r * 5));
        }
        for (LivingEntity enemy : Combat.enemiesNear(player, center, 6.0)) {
            Combat.damage(player, enemy, 6.0);
            Vector push = enemy.getLocation().toVector().subtract(center.toVector()).setY(0);
            if (push.lengthSquared() < 0.01) push = new Vector(0.1, 0, 0);
            enemy.setVelocity(push.normalize().multiply(2.0).setY(0.8));
            enemy.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 15, 1, false, false, true));
        }
        return true;
    }
}
