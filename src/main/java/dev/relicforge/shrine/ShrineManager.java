package dev.relicforge.shrine;

import dev.relicforge.DataStore;
import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

/**
 * Shrines are the custom altars. A Shrine is a placed Shrine Core with four pillars
 * at its diagonal corners. Right-clicking the core with a Dormant Relic starts an
 * Awakening ritual that the whole server is told about.
 */
public final class ShrineManager {

    private static final int[][] CORNERS = {{2, 2}, {2, -2}, {-2, 2}, {-2, -2}};

    private final RelicforgePlugin plugin;
    private final Map<Location, ItemDisplay> displays = new HashMap<>();
    private final Map<Location, Ritual> rituals = new HashMap<>();
    private float spin = 0f;

    public ShrineManager(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ structure

    public Material pillarMaterial() {
        Material m = Material.matchMaterial(plugin.getConfig().getString("shrine.pillar-block", "CRYING_OBSIDIAN"));
        return m == null || !m.isBlock() ? Material.CRYING_OBSIDIAN : m;
    }

    public int pillarHeight() {
        return Math.max(0, plugin.getConfig().getInt("shrine.pillar-height", 2));
    }

    /** Block positions of pillar pieces that are missing or the wrong block. */
    public List<Block> missingPillars(Location core) {
        List<Block> missing = new ArrayList<>();
        Material want = pillarMaterial();
        Block base = core.getBlock();
        for (int[] c : CORNERS) {
            for (int y = 0; y < pillarHeight(); y++) {
                Block b = base.getRelative(c[0], y, c[1]);
                if (b.getType() != want) missing.add(b);
            }
        }
        return missing;
    }

    public boolean isPillarBlock(Block block) {
        for (Location core : plugin.data().shrines()) {
            if (!core.getWorld().equals(block.getWorld())) continue;
            int dx = block.getX() - core.getBlockX();
            int dy = block.getY() - core.getBlockY();
            int dz = block.getZ() - core.getBlockZ();
            if (Math.abs(dx) == 2 && Math.abs(dz) == 2 && dy >= 0 && dy < pillarHeight()) return true;
        }
        return false;
    }

    public void showMissing(Player player, List<Block> missing) {
        for (Block b : missing) {
            player.spawnParticle(Particle.DUST, b.getLocation().add(0.5, 0.5, 0.5), 12, 0.25, 0.25, 0.25, 0,
                    new Particle.DustOptions(Color.fromRGB(0xFF4040), 1.2f));
        }
    }

    // ------------------------------------------------------------- displays

    public void spawnLoadedDisplays() {
        for (Location core : plugin.data().shrines()) {
            if (core.isChunkLoaded()) spawnDisplay(core);
        }
    }

    public void spawnDisplay(Location core) {
        Location key = DataStore.normalize(core);
        removeDisplay(key);
        Location at = key.clone().add(0.5, 1.6, 0.5);
        ItemStack shown = displayItem(key);
        ItemDisplay display = key.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(shown);
            d.setPersistent(false);
            d.setBillboard(Display.Billboard.FIXED);
            d.setGlowing(rituals.containsKey(key));
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(0.75f, 0.75f, 0.75f), new AxisAngle4f()));
        });
        displays.put(key, display);
    }

    public void removeDisplay(Location core) {
        ItemDisplay d = displays.remove(DataStore.normalize(core));
        if (d != null && d.isValid()) d.remove();
    }

    public void removeDisplaysInChunk(Chunk chunk) {
        Iterator<Map.Entry<Location, ItemDisplay>> it = displays.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Location, ItemDisplay> e = it.next();
            Location l = e.getKey();
            if (l.getWorld().equals(chunk.getWorld()) && (l.getBlockX() >> 4) == chunk.getX() && (l.getBlockZ() >> 4) == chunk.getZ()) {
                if (e.getValue().isValid()) e.getValue().remove();
                it.remove();
            }
        }
    }

    public void spawnDisplaysInChunk(Chunk chunk) {
        for (Location core : plugin.data().shrines()) {
            if (core.getWorld().equals(chunk.getWorld())
                    && (core.getBlockX() >> 4) == chunk.getX() && (core.getBlockZ() >> 4) == chunk.getZ()) {
                spawnDisplay(core);
            }
        }
    }

    private ItemStack displayItem(Location key) {
        Ritual r = rituals.get(key);
        return r != null ? plugin.items().dormant(r.type) : plugin.items().relicCore();
    }

    /** Runs every 2 ticks: spins displays and draws ambient particles. */
    public void tick() {
        spin += 0.08f;
        for (Map.Entry<Location, ItemDisplay> e : displays.entrySet()) {
            ItemDisplay d = e.getValue();
            if (!d.isValid()) continue;
            float bob = (float) Math.sin(spin) * 0.12f;
            d.setInterpolationDuration(2);
            d.setInterpolationDelay(0);
            d.setTransformation(new Transformation(new Vector3f(0, bob, 0), new AxisAngle4f(spin, 0, 1, 0),
                    new Vector3f(0.75f, 0.75f, 0.75f), new AxisAngle4f()));

            Location core = e.getKey();
            World w = core.getWorld();
            boolean active = rituals.containsKey(core);
            if (w.getNearbyPlayers(core, 32).isEmpty()) continue;
            w.spawnParticle(Particle.ENCHANT, core.clone().add(0.5, 2.2, 0.5), active ? 12 : 3, 0.6, 0.4, 0.6, 1.0);
            if (pillarHeight() > 0 && missingPillars(core).isEmpty()) {
                for (int[] c : CORNERS) {
                    Location top = core.clone().add(c[0] + 0.5, pillarHeight() + 0.2, c[1] + 0.5);
                    w.spawnParticle(active ? Particle.SOUL_FIRE_FLAME : Particle.END_ROD, top, 1, 0.05, 0.05, 0.05, 0.01);
                }
            }
        }
    }

    // -------------------------------------------------------------- rituals

    public boolean hasRitual(Location core) {
        return rituals.containsKey(DataStore.normalize(core));
    }

    public boolean isRelicInRitual(RelicType type) {
        for (Ritual r : rituals.values()) if (r.type == type) return true;
        return false;
    }

    public Collection<Ritual> activeRituals() {
        return Collections.unmodifiableCollection(rituals.values());
    }

    /** Try to begin an Awakening. Returns true if the dormant item should be consumed. */
    public boolean startRitual(Player player, Location core, RelicType type) {
        Location key = DataStore.normalize(core);
        Component prefix = plugin.prefix();
        if (rituals.containsKey(key)) {
            player.sendMessage(prefix.append(Component.text("This Shrine is already channeling an Awakening.", NamedTextColor.RED)));
            return false;
        }
        if (plugin.isUnique(type) && plugin.data().isClaimed(type)) {
            player.sendMessage(prefix.append(Component.text(type.displayName() + " has already been awakened on this server.", NamedTextColor.RED)));
            return false;
        }
        if (isRelicInRitual(type)) {
            player.sendMessage(prefix.append(Component.text("Someone is already awakening " + type.displayName() + ".", NamedTextColor.RED)));
            return false;
        }
        int maxConcurrent = plugin.getConfig().getInt("ritual.max-concurrent", 1);
        if (maxConcurrent > 0 && rituals.size() >= maxConcurrent) {
            player.sendMessage(prefix.append(Component.text("Another Awakening is already underway. Wait for it to finish.", NamedTextColor.RED)));
            return false;
        }
        for (Ritual r : rituals.values()) {
            if (r.channeler.equals(player.getUniqueId())) {
                player.sendMessage(prefix.append(Component.text("You are already channeling an Awakening.", NamedTextColor.RED)));
                return false;
            }
        }
        List<Block> missing = missingPillars(key);
        if (!missing.isEmpty()) {
            player.sendMessage(prefix.append(Component.text("The Shrine is incomplete. " + missing.size()
                    + " pillar block(s) missing (shown in red).", NamedTextColor.RED)));
            showMissing(player, missing);
            return false;
        }

        Ritual ritual = new Ritual(this, plugin, type, player, key, plugin.getConfig().getInt("ritual.duration-seconds", 300));
        rituals.put(key, ritual);
        spawnDisplay(key);
        ritual.begin();
        return true;
    }

    void finish(Ritual ritual) {
        rituals.remove(ritual.core);
        if (ritual.core.isChunkLoaded() && plugin.data().isShrine(ritual.core)) spawnDisplay(ritual.core);
    }

    /** On shutdown, cancel every ritual and hand back the dormant relic. */
    public void shutdown() {
        for (Ritual r : new ArrayList<>(rituals.values())) r.abortForShutdown();
        rituals.clear();
        for (ItemDisplay d : displays.values()) if (d.isValid()) d.remove();
        displays.clear();
    }

    /** Show active ritual bossbars to a player who just joined. */
    public void showBars(Player player) {
        for (Ritual r : rituals.values()) player.showBossBar(r.bar);
    }

    /** Drop an item at the top of a shrine, protected from despawning and damage. */
    void dropAtShrine(Location core, ItemStack item) {
        Location at = core.clone().add(0.5, 1.2, 0.5);
        Item dropped = core.getWorld().dropItem(at, item);
        dropped.setVelocity(new org.bukkit.util.Vector());
        dropped.setUnlimitedLifetime(true);
        dropped.setInvulnerable(true);
        dropped.setGlowing(true);
    }

    static BossBar.Color barColor(RelicType type) {
        return switch (type) {
            case EMBERFANG -> BossBar.Color.RED;
            case TIDECALLER, FROSTBIND -> BossBar.Color.BLUE;
            case GALEHEART -> BossBar.Color.WHITE;
            case GRAVEMOURN, THORNWHISPER -> BossBar.Color.GREEN;
            case STORMPIERCER -> BossBar.Color.YELLOW;
            case VOIDSTEP -> BossBar.Color.PURPLE;
            default -> BossBar.Color.PINK;
        };
    }
}
