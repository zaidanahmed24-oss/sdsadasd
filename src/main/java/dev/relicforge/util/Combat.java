package dev.relicforge.util;

import dev.relicforge.RelicforgePlugin;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Shared helpers for ability targeting and damage. */
public final class Combat {

    private static RelicforgePlugin plugin;
    private static boolean dealingAbilityDamage = false;

    private Combat() { }

    public static void init(RelicforgePlugin instance) {
        plugin = instance;
    }

    /** True while an ability is applying damage, so passives don't trigger off ability hits. */
    public static boolean isAbilityDamage() {
        return dealingAbilityDamage;
    }

    /** Whether an ability used by {@code owner} is allowed to affect {@code entity}. */
    public static boolean isEnemy(Player owner, Entity entity) {
        if (!(entity instanceof LivingEntity living)) return false;
        if (entity.equals(owner) || living.isDead() || !living.isValid()) return false;
        if (entity instanceof ArmorStand) return false;
        if (entity instanceof Player target) {
            if (target.getGameMode() == GameMode.CREATIVE || target.getGameMode() == GameMode.SPECTATOR) return false;
            return !plugin.data().trusts(owner.getUniqueId(), target.getUniqueId());
        }
        if (entity instanceof Tameable pet && pet.isTamed() && pet.getOwner() != null) {
            if (pet.getOwner().getUniqueId().equals(owner.getUniqueId())) return false;
            if (plugin.data().trusts(owner.getUniqueId(), pet.getOwner().getUniqueId())) return false;
        }
        if (!plugin.getConfig().getBoolean("abilities.hit-mobs", true)) return false;
        if (!plugin.getConfig().getBoolean("abilities.hit-passive-mobs", true)
                && !(entity instanceof Enemy) && !(entity instanceof Player)) return false;
        return true;
    }

    /** Applies ability damage, scaled by the global multiplier in config.yml. */
    public static void damage(Player source, LivingEntity target, double amount) {
        double scaled = amount * plugin.getConfig().getDouble("abilities.damage-multiplier", 1.0);
        if (scaled <= 0) return;
        dealingAbilityDamage = true;
        try {
            target.setNoDamageTicks(0);
            target.damage(scaled, source);
        } finally {
            dealingAbilityDamage = false;
        }
    }

    public static List<LivingEntity> enemiesNear(Player owner, Location center, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (!isEnemy(owner, e)) continue;
            if (e.getLocation().distanceSquared(center) <= radius * radius) out.add((LivingEntity) e);
        }
        return out;
    }

    /** The first enemy along the player's line of sight, stopping at solid blocks. */
    public static LivingEntity lookTarget(Player player, double range) {
        Location eye = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTrace(eye, eye.getDirection(), range,
                FluidCollisionMode.NEVER, true, 0.6, e -> isEnemy(player, e));
        if (hit == null || hit.getHitEntity() == null) return null;
        return (LivingEntity) hit.getHitEntity();
    }

    /** Farthest safe point along the player's view, stopping just short of any wall. */
    public static Location lookPoint(Player player, double range) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        double distance = hit == null ? range : Math.max(0, hit.getHitPosition().distance(eye.toVector()) - 0.8);
        return eye.clone().add(dir.multiply(distance));
    }

    public static void particleLine(World world, Location from, Location to, Particle particle, double step) {
        Vector diff = to.toVector().subtract(from.toVector());
        double length = diff.length();
        if (length < 0.01) return;
        Vector unit = diff.multiply(1.0 / length);
        for (double d = 0; d <= length; d += step) {
            world.spawnParticle(particle, from.clone().add(unit.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
    }

    public static void particleRing(World world, Location center, double radius, Particle particle, int points) {
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            world.spawnParticle(particle, center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius),
                    1, 0, 0, 0, 0);
        }
    }

    /**
     * Holds an entity in place for a number of ticks. The entity can still look around
     * and attack, but any movement away from its anchor is undone.
     */
    public static void root(LivingEntity target, int ticks) {
        Location anchor = target.getLocation().clone();
        target.addPotionEffect(new org.bukkit.potion.PotionEffect(
                org.bukkit.potion.PotionEffectType.SLOWNESS, ticks, 6, false, false, true));
        new org.bukkit.scheduler.BukkitRunnable() {
            int elapsed = 0;
            @Override
            public void run() {
                if (elapsed++ >= ticks || !target.isValid() || target.isDead()
                        || !target.getWorld().equals(anchor.getWorld())) {
                    cancel();
                    return;
                }
                Location now = target.getLocation();
                if (now.distanceSquared(anchor) > 0.09) {
                    Location back = anchor.clone();
                    back.setYaw(now.getYaw());
                    back.setPitch(now.getPitch());
                    target.teleport(back);
                }
                target.setVelocity(new Vector(0, Math.min(0, target.getVelocity().getY()), 0));
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Is {@code attacker} standing behind {@code target}? */
    public static boolean isBehind(Entity attacker, LivingEntity target) {
        Vector facing = target.getLocation().getDirection().setY(0);
        Vector toAttacker = attacker.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
        if (facing.lengthSquared() < 1e-6 || toAttacker.lengthSquared() < 1e-6) return false;
        return facing.normalize().dot(toAttacker.normalize()) < -0.5;
    }
}
