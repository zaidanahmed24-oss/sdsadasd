package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.util.Combat;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class Frostbind extends RelicWeapon {

    public Frostbind(RelicforgePlugin plugin) {
        super(plugin);
    }

    @Override
    public RelicType type() {
        return RelicType.FROSTBIND;
    }

    // Rime: chill and slow on hit.
    @Override
    public void onHit(Player attacker, LivingEntity target, EntityDamageByEntityEvent event) {
        chill(target, 80);
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, false, false, true));
        target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.02);
    }

    // Glacier Lance: an ice spear that flies forward and pierces the first enemy.
    @Override
    public boolean ability1(Player player) {
        Location start = player.getEyeLocation();
        Vector step = start.getDirection().multiply(1.2);
        World w = player.getWorld();
        w.playSound(start, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 1.4f);
        w.playSound(start, Sound.BLOCK_GLASS_BREAK, 0.7f, 1.8f);

        new BukkitRunnable() {
            final Location pos = start.clone();
            int steps = 0;
            @Override
            public void run() {
                for (int sub = 0; sub < 2; sub++) {
                    pos.add(step);
                    if (++steps > 17 || !pos.getBlock().isPassable()) {
                        w.spawnParticle(Particle.ITEM_SNOWBALL, pos, 20, 0.2, 0.2, 0.2, 0.1);
                        cancel();
                        return;
                    }
                    w.spawnParticle(Particle.SNOWFLAKE, pos, 4, 0.05, 0.05, 0.05, 0.01);
                    w.spawnParticle(Particle.END_ROD, pos, 1, 0, 0, 0, 0);
                    for (LivingEntity enemy : Combat.enemiesNear(player, pos, 1.3)) {
                        Combat.damage(player, enemy, 7.0);
                        enemy.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2, false, false, true));
                        chill(enemy, 200);
                        w.spawnParticle(Particle.ITEM_SNOWBALL, enemy.getLocation().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.1);
                        w.playSound(enemy.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);
                        cancel();
                        return;
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    // Frozen Tomb: encase the target in ice and root them.
    @Override
    public boolean ability2(Player player) {
        LivingEntity target = Combat.lookTarget(player, 15);
        if (target == null) {
            player.sendActionBar(net.kyori.adventure.text.Component.text("No target in sight.",
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
            return false;
        }
        int duration = plugin.getConfig().getInt("relics.frostbind.tomb-duration-ticks", 50);
        Combat.damage(player, target, 4.0);
        Combat.root(target, duration);
        chill(target, 240);

        World w = target.getWorld();
        w.playSound(target.getLocation(), Sound.BLOCK_POWDER_SNOW_PLACE, 1.2f, 0.6f);
        w.playSound(target.getLocation(), Sound.BLOCK_GLASS_PLACE, 1f, 0.6f);

        if (plugin.getConfig().getBoolean("relics.frostbind.tomb-places-ice", true)) {
            Block feet = target.getLocation().getBlock();
            BlockFace[] sides = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
            for (int dy = 0; dy <= 1; dy++) {
                Block level = feet.getRelative(0, dy, 0);
                for (BlockFace face : sides) plugin.tempBlocks().place(level.getRelative(face), Material.PACKED_ICE, duration);
            }
            plugin.tempBlocks().place(feet.getRelative(0, 2, 0), Material.PACKED_ICE, duration);
        }

        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (t > duration || !target.isValid()) {
                    cancel();
                    return;
                }
                w.spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 6, 0.5, 0.8, 0.5, 0);
                t += 5;
            }
        }.runTaskTimer(plugin, 0L, 5L);
        return true;
    }

    private static void chill(LivingEntity target, int ticks) {
        target.setFreezeTicks(Math.min(target.getMaxFreezeTicks() + 100, target.getFreezeTicks() + ticks));
    }
}
