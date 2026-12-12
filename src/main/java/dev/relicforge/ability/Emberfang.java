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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Emberfang extends RelicWeapon {

    private final Map<UUID, Integer> hitCounter = new HashMap<>();

    public Emberfang(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.EMBERFANG;
    }

    // Kindling: ignite, and every 4th hit erupts.
    @Override
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        target.setFireTicks(Math.max(target.getFireTicks(), 60));
        int count = hitCounter.merge(attacker.getUniqueId(), 1, Integer::sum);
        if (count >= 4) {
            hitCounter.put(attacker.getUniqueId(), 0);
            event.setDamage(event.getDamage() + 4.0);
            World w = target.getWorld();
            Location at = target.getLocation().add(0, 1, 0);
            w.spawnParticle(Particle.FLAME, at, 30, 0.3, 0.5, 0.3, 0.08);
            w.spawnParticle(Particle.LAVA, at, 6, 0.3, 0.3, 0.3, 0);
            w.playSound(at, Sound.ITEM_FIRECHARGE_USE, 1f, 0.8f);
        }
    }

    @Override
    public String hudExtra(Player player) {
        int count = hitCounter.getOrDefault(player.getUniqueId(), 0);
        return "Heat " + count + "/4";
    }

    // Flare Dash: dash forward, scorching everything you pass through.
    @Override
    public boolean ability1(Player player) {
        Vector dir = player.getLocation().getDirection();
        dir.setY(Math.max(-0.1, Math.min(0.25, dir.getY())));
        player.setVelocity(dir.normalize().multiply(1.9).setY(0.25));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1.2f);

        Set<UUID> struck = new HashSet<>();
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks++ > 10 || !player.isOnline()) {
                    cancel();
                    return;
                }
                player.setFallDistance(0);
                Location feet = player.getLocation();
                feet.getWorld().spawnParticle(Particle.FLAME, feet.clone().add(0, 0.3, 0), 8, 0.3, 0.2, 0.3, 0.02);
                feet.getWorld().spawnParticle(Particle.LARGE_SMOKE, feet.clone().add(0, 0.5, 0), 2, 0.2, 0.2, 0.2, 0);
                for (LivingEntity enemy : Combat.enemiesNear(player, feet.clone().add(0, 1, 0), 2.0)) {
                    if (!struck.add(enemy.getUniqueId())) continue;
                    Combat.damage(player, enemy, 6.0);
                    enemy.setFireTicks(Math.max(enemy.getFireTicks(), 80));
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return true;
    }

    // Cinderfall: a ring of fire collapses inward, then detonates.
    @Override
    public boolean ability2(Player player) {
        World w = player.getWorld();
        w.playSound(player.getLocation(), Sound.ENTITY_CREEPER_PRIMED, 1f, 0.6f);
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                Location center = player.getLocation().add(0, 0.2, 0);
                if (ticks < 20) {
                    double radius = 5.0 - ticks * 0.2;
                    Combat.particleRing(w, center, radius, Particle.FLAME, 36);
                    ticks++;
                    return;
                }
                cancel();
                w.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1);
                for (double r = 1; r <= 5; r += 1) Combat.particleRing(w, center, r, Particle.FLAME, (int) (r * 14));
                w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.9f);
                for (LivingEntity enemy : Combat.enemiesNear(player, center, 5.0)) {
                    Combat.damage(player, enemy, 10.0);
                    enemy.setFireTicks(Math.max(enemy.getFireTicks(), 100));
                    Vector push = enemy.getLocation().toVector().subtract(center.toVector());
                    if (push.lengthSquared() < 0.01) push = new Vector(0, 0, 0.1);
                    enemy.setVelocity(push.normalize().multiply(1.2).setY(0.55));
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    @Override
    public void forget(Player player) {
        hitCounter.remove(player.getUniqueId());
    }
}
