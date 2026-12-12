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
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class Tidecaller extends RelicWeapon {

    public Tidecaller(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.TIDECALLER;
    }

    // Undertow: water buffs while held.
    @Override
    public void onHeldTick(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 40, 0, true, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 40, 0, true, false, true));
    }

    // Undertow: +30% damage to targets that are wet.
    @Override
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        if (target.isInWaterOrRain()) {
            event.setDamage(event.getDamage() * 1.3);
            target.getWorld().spawnParticle(Particle.SPLASH, target.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.1);
        }
    }

    // Surge: ride a wave forward and batter anyone in the way.
    @Override
    public boolean ability1(Player player) {
        Vector dir = player.getLocation().getDirection();
        Vector launch = dir.clone().multiply(2.2);
        launch.setY(Math.max(0.3, Math.min(1.0, launch.getY() + 0.3)));
        player.setVelocity(launch);
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20, 0, true, false, true));
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 1f);

        Set<UUID> struck = new HashSet<>();
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks++ > 14 || !player.isOnline()) {
                    cancel();
                    return;
                }
                player.setFallDistance(0);
                Location at = player.getLocation().add(0, 0.8, 0);
                World w = at.getWorld();
                w.spawnParticle(Particle.SPLASH, at, 25, 0.4, 0.4, 0.4, 0.2);
                w.spawnParticle(Particle.BUBBLE_POP, at, 8, 0.4, 0.4, 0.4, 0.05);
                for (LivingEntity enemy : Combat.enemiesNear(player, at, 2.2)) {
                    if (!struck.add(enemy.getUniqueId())) continue;
                    Combat.damage(player, enemy, 5.0);
                    Vector shove = player.getVelocity().clone().setY(0);
                    if (shove.lengthSquared() > 0.01) enemy.setVelocity(shove.normalize().multiply(1.1).setY(0.45));
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return true;
    }

    // Maelstrom: a whirlpool that pulls enemies in and wears them down.
    @Override
    public boolean ability2(Player player) {
        Location center = player.getLocation().clone();
        World w = center.getWorld();
        w.playSound(center, Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.5f, 0.7f);
        w.playSound(center, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1f, 0.6f);

        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks > 80 || !player.isOnline()) {
                    cancel();
                    return;
                }
                double spin = ticks * 0.35;
                for (int arm = 0; arm < 3; arm++) {
                    for (double r = 0.5; r <= 7; r += 0.75) {
                        double a = spin + arm * (2 * Math.PI / 3) + r * 0.45;
                        Location p = center.clone().add(Math.cos(a) * r, 0.2 + (7 - r) * 0.12, Math.sin(a) * r);
                        w.spawnParticle(Particle.FALLING_WATER, p, 1, 0, 0, 0, 0);
                        if (ticks % 4 == 0) w.spawnParticle(Particle.BUBBLE_POP, p, 1, 0, 0, 0, 0);
                    }
                }
                for (LivingEntity enemy : Combat.enemiesNear(player, center, 7.0)) {
                    Vector pull = center.toVector().subtract(enemy.getLocation().toVector());
                    if (pull.lengthSquared() > 1) {
                        Vector v = pull.normalize().multiply(0.28);
                        v.setY(Math.min(enemy.getVelocity().getY(), 0.05));
                        enemy.setVelocity(v);
                    }
                    enemy.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 1, false, false, true));
                    if (ticks % 10 == 0) Combat.damage(player, enemy, 1.5);
                }
                if (ticks % 20 == 0) w.playSound(center, Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.2f, 0.8f);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }
}
