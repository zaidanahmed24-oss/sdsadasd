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

import java.util.*;

public final class Stormpiercer extends RelicWeapon {

    private static final int MAX_CHARGE = 5;
    private final Map<UUID, Integer> charge = new HashMap<>();
    private final Random random = new Random();

    public Stormpiercer(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.STORMPIERCER;
    }

    // Static: build charge; a full charge calls down lightning on the next hit.
    @Override
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        int c = charge.getOrDefault(attacker.getUniqueId(), 0);
        if (c >= MAX_CHARGE) {
            charge.put(attacker.getUniqueId(), 0);
            target.getWorld().strikeLightningEffect(target.getLocation());
            event.setDamage(event.getDamage() + 5.0);
        } else {
            charge.put(attacker.getUniqueId(), c + 1);
            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.2);
        }
    }

    @Override
    public String hudExtra(Player player) {
        int c = charge.getOrDefault(player.getUniqueId(), 0);
        return c >= MAX_CHARGE ? "Static CHARGED" : "Static " + c + "/" + MAX_CHARGE;
    }

    // Arc Lance: lightning to your target, chaining to up to 3 more.
    @Override
    public boolean ability1(Player player) {
        LivingEntity first = Combat.lookTarget(player, 25);
        if (first == null) {
            player.sendActionBar(net.kyori.adventure.text.Component.text("No target in sight.",
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
            return false;
        }
        World w = player.getWorld();
        Combat.particleLine(w, player.getEyeLocation(), first.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 0.4);
        w.strikeLightningEffect(first.getLocation());
        Combat.damage(player, first, 7.0);

        Set<UUID> hit = new HashSet<>();
        hit.add(first.getUniqueId());
        LivingEntity current = first;
        for (int i = 0; i < 3; i++) {
            LivingEntity next = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity candidate : Combat.enemiesNear(player, current.getLocation(), 6.0)) {
                if (hit.contains(candidate.getUniqueId())) continue;
                double d = candidate.getLocation().distanceSquared(current.getLocation());
                if (d < best) {
                    best = d;
                    next = candidate;
                }
            }
            if (next == null) break;
            Combat.particleLine(w, current.getLocation().add(0, 1, 0), next.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 0.3);
            Combat.particleLine(w, current.getLocation().add(0, 1, 0), next.getLocation().add(0, 1, 0), Particle.END_ROD, 0.6);
            Combat.damage(player, next, 4.0);
            w.playSound(next.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1.6f);
            hit.add(next.getUniqueId());
            current = next;
        }
        return true;
    }

    // Thunderhead: a storm cloud follows you, striking an enemy every second.
    @Override
    public boolean ability2(Player player) {
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1.2f);
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks > 120 || !player.isOnline() || player.isDead()) {
                    cancel();
                    return;
                }
                Location cloud = player.getLocation().add(0, 4.2, 0);
                World w = cloud.getWorld();
                w.spawnParticle(Particle.CLOUD, cloud, 25, 1.6, 0.25, 1.6, 0);
                w.spawnParticle(Particle.LARGE_SMOKE, cloud, 6, 1.4, 0.2, 1.4, 0);
                if (ticks % 4 == 0) w.spawnParticle(Particle.ELECTRIC_SPARK, cloud, 8, 1.4, 0.2, 1.4, 0.1);
                if (ticks > 0 && ticks % 20 == 0) {
                    List<LivingEntity> targets = Combat.enemiesNear(player, player.getLocation(), 10.0);
                    if (!targets.isEmpty()) {
                        LivingEntity t = targets.get(random.nextInt(targets.size()));
                        Combat.particleLine(w, cloud, t.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 0.35);
                        w.strikeLightningEffect(t.getLocation());
                        Combat.damage(player, t, 5.0);
                    }
                }
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    @Override
    public void forget(Player player) {
        charge.remove(player.getUniqueId());
    }
}
