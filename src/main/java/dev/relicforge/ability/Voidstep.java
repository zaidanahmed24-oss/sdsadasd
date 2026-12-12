package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.util.Combat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Voidstep extends RelicWeapon {

    private record Mark(UUID target, long expires) { }

    private final Map<UUID, Mark> marks = new HashMap<>();

    public Voidstep(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.VOIDSTEP;
    }

    // Backstab: +40% damage from behind.
    @Override
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        if (Combat.isBehind(attacker, target)) {
            event.setDamage(event.getDamage() * 1.4);
            World w = target.getWorld();
            w.spawnParticle(Particle.REVERSE_PORTAL, target.getLocation().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.05);
            w.spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.2);
            w.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.6f);
        }
    }

    @Override
    public String hudExtra(Player player) {
        Mark mark = marks.get(player.getUniqueId());
        if (mark == null || mark.expires() < System.currentTimeMillis()) return null;
        long left = (mark.expires() - System.currentTimeMillis() + 999) / 1000;
        return "Rift open " + left + "s";
    }

    // Blink: short-range teleport where you look.
    @Override
    public boolean ability1(Player player) {
        double range = plugin.getConfig().getDouble("relics.voidstep.blink-range", 10.0);
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection();
        double maxDist = Combat.lookPoint(player, range).distance(eye);

        Location destination = null;
        for (double d = maxDist; d >= 1.0; d -= 0.5) {
            Location feet = eye.clone().add(dir.clone().multiply(d)).subtract(0, player.getEyeHeight(), 0);
            if (isStandable(feet)) {
                destination = feet;
                break;
            }
        }
        if (destination == null) {
            player.sendActionBar(Component.text("No room to blink there.", NamedTextColor.GRAY));
            return false;
        }
        destination.setYaw(player.getLocation().getYaw());
        destination.setPitch(player.getLocation().getPitch());
        teleportWithFx(player, destination);
        return true;
    }

    // Rift Mark: mark a target, then use again to step behind them.
    @Override
    public boolean ability2(Player player) {
        Mark mark = marks.get(player.getUniqueId());
        if (mark != null && mark.expires() >= System.currentTimeMillis()) {
            Entity entity = plugin.getServer().getEntity(mark.target());
            marks.remove(player.getUniqueId());
            if (!(entity instanceof LivingEntity target) || !target.isValid()
                    || !target.getWorld().equals(player.getWorld())
                    || target.getLocation().distanceSquared(player.getLocation()) > 40 * 40) {
                player.sendActionBar(Component.text("Your mark slipped away.", NamedTextColor.GRAY));
                return false;
            }
            Vector back = target.getLocation().getDirection().setY(0);
            if (back.lengthSquared() < 1e-6) back = new Vector(0, 0, 1);
            Location behind = target.getLocation().subtract(back.normalize().multiply(1.6));
            if (!isStandable(behind)) behind = target.getLocation();
            Vector look = target.getLocation().toVector().subtract(behind.toVector());
            behind.setDirection(look.lengthSquared() < 1e-6 ? target.getLocation().getDirection() : look);
            target.removePotionEffect(PotionEffectType.GLOWING);
            teleportWithFx(player, behind);
            return true; // cooldown starts after the jump
        }

        LivingEntity target = Combat.lookTarget(player, 20);
        if (target == null) {
            player.sendActionBar(Component.text("No target in sight.", NamedTextColor.GRAY));
            return false;
        }
        marks.put(player.getUniqueId(), new Mark(target.getUniqueId(), System.currentTimeMillis() + 8000));
        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 160, 0, false, false, false));
        target.getWorld().spawnParticle(Particle.WITCH, target.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.4f);
        player.sendActionBar(Component.text("Marked. Use Rift Mark again within 8s.", RelicType.VOIDSTEP.color()));
        return false; // marking is free; the jump costs the cooldown
    }

    private void teleportWithFx(Player player, Location to) {
        World w = player.getWorld();
        Location from = player.getLocation();
        w.spawnParticle(Particle.PORTAL, from.clone().add(0, 1, 0), 60, 0.3, 0.8, 0.3, 0.6);
        w.spawnParticle(Particle.REVERSE_PORTAL, from.clone().add(0, 1, 0), 20, 0.3, 0.8, 0.3, 0.05);
        w.playSound(from, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);
        Vector velocity = player.getVelocity();
        player.teleport(to);
        player.setVelocity(velocity);
        player.setFallDistance(0);
        w.spawnParticle(Particle.REVERSE_PORTAL, to.clone().add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.05);
        w.playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
    }

    private static boolean isStandable(Location feet) {
        return feet.getBlock().isPassable() && feet.clone().add(0, 1, 0).getBlock().isPassable();
    }

    @Override
    public void forget(Player player) {
        marks.remove(player.getUniqueId());
    }
}
