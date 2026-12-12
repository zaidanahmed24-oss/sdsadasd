package dev.relicforge.shrine;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;

/**
 * An Awakening in progress. The channeler must stay near the Shrine, stay alive,
 * and keep all four pillars standing until the timer runs out.
 */
public final class Ritual {

    final RelicType type;
    final UUID channeler;
    final String channelerName;
    final Location core;
    final BossBar bar;

    private final ShrineManager shrines;
    private final RelicforgePlugin plugin;
    private final int totalSeconds;
    private int secondsLeft;
    private BukkitTask task;
    private boolean over = false;

    Ritual(ShrineManager shrines, RelicforgePlugin plugin, RelicType type, Player channeler, Location core, int seconds) {
        this.shrines = shrines;
        this.plugin = plugin;
        this.type = type;
        this.channeler = channeler.getUniqueId();
        this.channelerName = channeler.getName();
        this.core = core;
        this.totalSeconds = Math.max(5, seconds);
        this.secondsLeft = this.totalSeconds;
        this.bar = BossBar.bossBar(title(), 0f, ShrineManager.barColor(type), BossBar.Overlay.NOTCHED_20);
    }

    public RelicType type() { return type; }
    public String channelerName() { return channelerName; }
    public Location core() { return core; }
    public int secondsLeft() { return secondsLeft; }

    void begin() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            p.showBossBar(bar);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 0.6f);
        }
        broadcast(Component.text(channelerName + " has begun awakening ", NamedTextColor.LIGHT_PURPLE)
                .append(Component.text(type.displayName(), type.color()).decorate(TextDecoration.BOLD))
                .append(Component.text("!", NamedTextColor.LIGHT_PURPLE)));
        announceWhere();
        broadcast(Component.text("Break a pillar or slay the channeler to stop it.", NamedTextColor.GRAY));

        task = new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                drawBeam(tick);
                if (tick % 5 == 0) secondTick();
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 4L);
    }

    private void secondTick() {
        if (over) return;
        String failReason = checkFailure();
        if (failReason != null) {
            fail(failReason);
            return;
        }
        secondsLeft--;
        bar.name(title());
        bar.progress(Math.max(0f, Math.min(1f, 1f - (float) secondsLeft / totalSeconds)));

        if (secondsLeft <= 0) {
            succeed();
            return;
        }
        int announceEvery = plugin.getConfig().getInt("ritual.announce-every-seconds", 60);
        if ((announceEvery > 0 && secondsLeft % announceEvery == 0) || secondsLeft == 30 || secondsLeft == 10) {
            broadcast(Component.text(type.displayName() + " awakens in " + format(secondsLeft) + ".", type.color()));
            announceWhere();
        }
    }

    private String checkFailure() {
        if (!plugin.data().isShrine(core)) return "the Shrine was destroyed";
        if (!shrines.missingPillars(core).isEmpty()) return "a pillar was broken";
        Player p = plugin.getServer().getPlayer(channeler);
        if (p == null || !p.isOnline()) return channelerName + " abandoned the ritual";
        if (p.isDead()) return channelerName + " was slain";
        double radius = plugin.getConfig().getDouble("ritual.channel-radius", 15);
        if (!p.getWorld().equals(core.getWorld()) || p.getLocation().distanceSquared(core) > radius * radius) {
            return channelerName + " strayed too far from the Shrine";
        }
        return null;
    }

    private void succeed() {
        end();
        World w = core.getWorld();
        Location top = core.clone().add(0.5, 1.5, 0.5);
        w.strikeLightningEffect(top);
        w.spawnParticle(Particle.TOTEM_OF_UNDYING, top, 120, 0.6, 1.2, 0.6, 0.5);
        w.spawnParticle(Particle.END_ROD, top, 60, 0.4, 2.0, 0.4, 0.1);

        ItemStack relic = plugin.items().awakened(type);
        Player p = plugin.getServer().getPlayer(channeler);
        if (p != null && p.isOnline()) {
            Map<Integer, ItemStack> overflow = p.getInventory().addItem(relic);
            overflow.values().forEach(item -> shrines.dropAtShrine(core, item));
        } else {
            shrines.dropAtShrine(core, relic);
        }
        if (plugin.isUnique(type)) plugin.data().setClaimed(type, channelerName, channeler);

        for (Player online : plugin.getServer().getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1f);
        }
        broadcast(Component.text(type.displayName(), type.color()).decorate(TextDecoration.BOLD)
                .append(Component.text(" has awakened in the hands of " + channelerName + "!", NamedTextColor.GOLD)));
    }

    private void fail(String reason) {
        end();
        shrines.dropAtShrine(core, plugin.items().dormant(type));
        core.getWorld().playSound(core, Sound.BLOCK_BEACON_DEACTIVATE, 1.5f, 0.6f);
        core.getWorld().spawnParticle(Particle.LARGE_SMOKE, core.clone().add(0.5, 1.5, 0.5), 60, 0.5, 0.8, 0.5, 0.05);
        broadcast(Component.text("The Awakening of " + type.displayName() + " failed: " + reason + ".", NamedTextColor.RED));
        broadcast(Component.text("The Dormant Relic lies at the Shrine for anyone to take.", NamedTextColor.GRAY));
    }

    void abortForShutdown() {
        if (over) return;
        end();
        ItemStack dormant = plugin.items().dormant(type);
        Player p = plugin.getServer().getPlayer(channeler);
        if (p != null && p.isOnline()) {
            p.getInventory().addItem(dormant).values().forEach(item -> p.getWorld().dropItem(p.getLocation(), item));
            p.sendMessage(plugin.prefix().append(Component.text(
                    "The server is restarting, so your Awakening was cancelled and the relic returned.", NamedTextColor.YELLOW)));
        } else {
            shrines.dropAtShrine(core, dormant);
        }
    }

    private void end() {
        over = true;
        if (task != null) task.cancel();
        for (Player p : plugin.getServer().getOnlinePlayers()) p.hideBossBar(bar);
        shrines.finish(this);
    }

    private void drawBeam(int tick) {
        if (over || !core.isChunkLoaded()) return;
        World w = core.getWorld();
        Location base = core.clone().add(0.5, 1.0, 0.5);
        for (double y = 0; y < 40; y += 1.5) {
            w.spawnParticle(Particle.END_ROD, base.clone().add(0, y, 0), 1, 0.05, 0.2, 0.05, 0);
        }
        double a = tick * 0.4;
        for (int i = 0; i < 3; i++) {
            double ang = a + i * (2 * Math.PI / 3);
            w.spawnParticle(Particle.WITCH, base.clone().add(Math.cos(ang) * 1.4, 0.4, Math.sin(ang) * 1.4), 2, 0, 0, 0, 0);
        }
        if (tick % 10 == 0) w.playSound(base, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.5f, 0.6f);
    }

    private Component title() {
        return Component.text("Awakening " + type.displayName() + " (" + channelerName + ") - " + format(secondsLeft), type.color());
    }

    private void announceWhere() {
        if (!plugin.getConfig().getBoolean("ritual.announce-coordinates", true)) return;
        broadcast(Component.text("Shrine at " + core.getBlockX() + ", " + core.getBlockY() + ", " + core.getBlockZ()
                + " in " + core.getWorld().getName(), NamedTextColor.GRAY));
    }

    private void broadcast(Component message) {
        plugin.getServer().broadcast(plugin.prefix().append(message));
    }

    private static String format(int seconds) {
        return seconds >= 60 ? (seconds / 60) + "m " + (seconds % 60) + "s" : seconds + "s";
    }
}
