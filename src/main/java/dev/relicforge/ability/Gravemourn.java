package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.util.Combat;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Gravemourn extends RelicWeapon {

    /** Player -> time (ms) until which their next hit is empowered by Wraithform. */
    private final Map<UUID, Long> empowered = new HashMap<>();

    public Gravemourn(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.GRAVEMOURN;
    }

    @Override
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        Long until = empowered.remove(attacker.getUniqueId());
        if (until != null && until > System.currentTimeMillis()) {
            event.setDamage(event.getDamage() + 8.0);
            attacker.removePotionEffect(PotionEffectType.INVISIBILITY);
            World w = target.getWorld();
            w.spawnParticle(Particle.SCULK_SOUL, target.getLocation().add(0, 1, 0), 25, 0.4, 0.6, 0.4, 0.05);
            w.playSound(target.getLocation(), Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1f, 1.2f);
        }
        // Soul Tithe: heal for a share of the damage dealt.
        heal(attacker, event.getDamage() * plugin.getConfig().getDouble("relics.gravemourn.lifesteal", 0.20));
        target.getWorld().spawnParticle(Particle.SOUL, target.getLocation().add(0, 1, 0), 3, 0.3, 0.4, 0.3, 0.02);
    }

    @Override
    public String hudExtra(Player player) {
        Long until = empowered.get(player.getUniqueId());
        return until != null && until > System.currentTimeMillis() ? "Next hit EMPOWERED" : null;
    }

    // Reap: sweep a wide arc in front, healing per enemy struck.
    @Override
    public boolean ability1(Player player) {
        World w = player.getWorld();
        Location origin = player.getLocation().add(0, 1, 0);
        Vector facing = origin.getDirection().setY(0);
        if (facing.lengthSquared() < 1e-6) facing = new Vector(0, 0, 1);
        facing.normalize();

        double yaw = Math.atan2(facing.getZ(), facing.getX());
        for (double a = -Math.PI / 3; a <= Math.PI / 3; a += Math.PI / 18) {
            for (double r = 1.5; r <= 5; r += 1.2) {
                Location p = origin.clone().add(Math.cos(yaw + a) * r, 0, Math.sin(yaw + a) * r);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0, 0, 0, 0);
            }
            w.spawnParticle(Particle.SWEEP_ATTACK, origin.clone().add(Math.cos(yaw + a) * 3, 0, Math.sin(yaw + a) * 3), 1);
        }
        w.playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
        w.playSound(origin, Sound.PARTICLE_SOUL_ESCAPE, 1.5f, 0.8f);

        int struck = 0;
        for (LivingEntity enemy : Combat.enemiesNear(player, origin, 5.0)) {
            Vector to = enemy.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
            if (to.lengthSquared() > 1e-6 && to.normalize().dot(facing) < 0.5) continue; // outside the 120 degree arc
            Combat.damage(player, enemy, 8.0);
            w.spawnParticle(Particle.SOUL, enemy.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0.03);
            struck++;
        }
        heal(player, Math.min(8.0, struck * 2.0));
        return true;
    }

    // Wraithform: vanish, gain speed, and empower the next hit.
    @Override
    public boolean ability2(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 100, 0, false, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1, false, false, true));
        empowered.put(player.getUniqueId(), System.currentTimeMillis() + 5000);
        World w = player.getWorld();
        w.spawnParticle(Particle.LARGE_SMOKE, player.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.02);
        w.spawnParticle(Particle.SOUL, player.getLocation().add(0, 1, 0), 15, 0.4, 0.8, 0.4, 0.03);
        w.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 0.6f);
        return true;
    }

    private static void heal(Player player, double amount) {
        if (amount <= 0 || player.isDead()) return;
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        double cap = max == null ? 20.0 : max.getValue();
        player.setHealth(Math.min(cap, player.getHealth() + amount));
    }

    @Override
    public void forget(Player player) {
        empowered.remove(player.getUniqueId());
    }
}
