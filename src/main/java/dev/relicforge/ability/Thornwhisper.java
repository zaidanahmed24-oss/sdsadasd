package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.util.Combat;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Thornwhisper extends RelicWeapon {

    /** Tag placed on Bramble Volley arrows so the combat listener can poison on hit. */
    public final NamespacedKey thornKey;
    private final Map<UUID, Integer> regenTimer = new HashMap<>();

    public Thornwhisper(RelicforgePlugin plugin) {
        super(plugin);
        this.thornKey = new NamespacedKey(plugin, "thorn_arrow");
    }

    @Override
    public RelicType type() {
        return RelicType.THORNWHISPER;
    }

    // Overgrowth: heal half a heart every 3 seconds while held.
    @Override
    public void onHeldTick(Player player) {
        int t = regenTimer.merge(player.getUniqueId(), 1, Integer::sum);
        if (t < 6) return;
        regenTimer.put(player.getUniqueId(), 0);
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        double cap = max == null ? 20.0 : max.getValue();
        if (player.getHealth() < cap && !player.isDead()) {
            player.setHealth(Math.min(cap, player.getHealth() + 1.0));
            player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 4, 0.3, 0.5, 0.3, 0);
        }
    }

    // Bramble Volley: five poisoned thorn arrows in a fan.
    @Override
    public boolean ability1(Player player) {
        Vector base = player.getEyeLocation().getDirection();
        World w = player.getWorld();
        for (int i = -2; i <= 2; i++) {
            Vector dir = rotateAroundY(base.clone(), Math.toRadians(i * 9));
            Arrow arrow = player.launchProjectile(Arrow.class, dir.multiply(2.6));
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            arrow.setDamage(2.0);
            arrow.setCritical(false);
            arrow.getPersistentDataContainer().set(thornKey, PersistentDataType.BYTE, (byte) 1);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (arrow.isValid()) arrow.remove();
            }, 100L);
        }
        w.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 0.7f);
        w.playSound(player.getLocation(), Sound.BLOCK_AZALEA_LEAVES_BREAK, 1f, 0.8f);
        w.spawnParticle(Particle.SPORE_BLOSSOM_AIR, player.getEyeLocation(), 20, 0.4, 0.3, 0.4, 0);
        return true;
    }

    // Rootsnare: bind and wound every enemy nearby.
    @Override
    public boolean ability2(Player player) {
        World w = player.getWorld();
        Location center = player.getLocation();
        int duration = plugin.getConfig().getInt("relics.thornwhisper.root-duration-ticks", 60);
        for (double r = 1; r <= 7; r += 1.5) Combat.particleRing(w, center.clone().add(0, 0.2, 0), r, Particle.COMPOSTER, (int) (r * 8));
        w.playSound(center, Sound.BLOCK_ROOTS_BREAK, 1.5f, 0.5f);
        w.playSound(center, Sound.BLOCK_BIG_DRIPLEAF_TILT_DOWN, 1f, 0.6f);
        for (LivingEntity enemy : Combat.enemiesNear(player, center, 7.0)) {
            Combat.damage(player, enemy, 4.0);
            Combat.root(enemy, duration);
            w.spawnParticle(Particle.BLOCK, enemy.getLocation().add(0, 0.3, 0), 30, 0.4, 0.3, 0.4, 0,
                    Material.MANGROVE_ROOTS.createBlockData());
            w.spawnParticle(Particle.HAPPY_VILLAGER, enemy.getLocation().add(0, 1, 0), 10, 0.4, 0.6, 0.4, 0);
        }
        return true;
    }

    private static Vector rotateAroundY(Vector v, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double x = v.getX() * cos - v.getZ() * sin;
        double z = v.getX() * sin + v.getZ() * cos;
        return v.setX(x).setZ(z);
    }

    @Override
    public void forget(Player player) {
        regenTimer.remove(player.getUniqueId());
    }
}
