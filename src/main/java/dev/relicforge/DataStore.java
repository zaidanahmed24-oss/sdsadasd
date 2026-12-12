package dev.relicforge;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Saves which relics have been awakened, where shrines are, and who trusts whom.
 * Everything lives in plugins/Relicforge/data.yml.
 */
public final class DataStore {

    public record Claim(String ownerName, UUID ownerId, long time) { }

    private final RelicforgePlugin plugin;
    private final File file;

    private final Map<RelicType, Claim> claims = new EnumMap<>(RelicType.class);
    private final Set<Location> shrines = new HashSet<>();
    private final Map<UUID, Set<UUID>> trusts = new HashMap<>();

    public DataStore(RelicforgePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public void load() {
        claims.clear();
        shrines.clear();
        trusts.clear();
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection claimSec = yml.getConfigurationSection("claims");
        if (claimSec != null) {
            for (String key : claimSec.getKeys(false)) {
                RelicType type = RelicType.fromId(key);
                if (type == null) continue;
                String name = claimSec.getString(key + ".owner-name", "unknown");
                String id = claimSec.getString(key + ".owner-uuid");
                long time = claimSec.getLong(key + ".time");
                claims.put(type, new Claim(name, id == null ? null : UUID.fromString(id), time));
            }
        }

        for (String raw : yml.getStringList("shrines")) {
            Location loc = parseLocation(raw);
            if (loc != null) shrines.add(loc);
        }

        ConfigurationSection trustSec = yml.getConfigurationSection("trusts");
        if (trustSec != null) {
            for (String key : trustSec.getKeys(false)) {
                try {
                    UUID owner = UUID.fromString(key);
                    Set<UUID> set = new HashSet<>();
                    for (String s : trustSec.getStringList(key)) set.add(UUID.fromString(s));
                    trusts.put(owner, set);
                } catch (IllegalArgumentException ignored) {
                    // skip malformed entries
                }
            }
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Map.Entry<RelicType, Claim> e : claims.entrySet()) {
            String base = "claims." + e.getKey().id();
            yml.set(base + ".owner-name", e.getValue().ownerName());
            yml.set(base + ".owner-uuid", e.getValue().ownerId() == null ? null : e.getValue().ownerId().toString());
            yml.set(base + ".time", e.getValue().time());
        }
        List<String> shrineList = new ArrayList<>();
        for (Location loc : shrines) shrineList.add(formatLocation(loc));
        yml.set("shrines", shrineList);
        for (Map.Entry<UUID, Set<UUID>> e : trusts.entrySet()) {
            List<String> list = new ArrayList<>();
            for (UUID u : e.getValue()) list.add(u.toString());
            yml.set("trusts." + e.getKey(), list);
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save data.yml: " + ex.getMessage());
        }
    }

    // --------------------------------------------------------------- claims

    public boolean isClaimed(RelicType type) { return claims.containsKey(type); }
    public Claim claim(RelicType type) { return claims.get(type); }

    public void setClaimed(RelicType type, String ownerName, UUID ownerId) {
        claims.put(type, new Claim(ownerName, ownerId, System.currentTimeMillis()));
        save();
    }

    public void unclaim(RelicType type) {
        claims.remove(type);
        save();
    }

    // -------------------------------------------------------------- shrines

    public Set<Location> shrines() { return Collections.unmodifiableSet(shrines); }

    public boolean isShrine(Location blockLoc) { return shrines.contains(normalize(blockLoc)); }

    public void addShrine(Location blockLoc) {
        shrines.add(normalize(blockLoc));
        save();
    }

    public void removeShrine(Location blockLoc) {
        shrines.remove(normalize(blockLoc));
        save();
    }

    // --------------------------------------------------------------- trusts

    public boolean trusts(UUID owner, UUID other) {
        Set<UUID> set = trusts.get(owner);
        return set != null && set.contains(other);
    }

    public boolean addTrust(UUID owner, UUID other) {
        boolean added = trusts.computeIfAbsent(owner, k -> new HashSet<>()).add(other);
        if (added) save();
        return added;
    }

    public boolean removeTrust(UUID owner, UUID other) {
        Set<UUID> set = trusts.get(owner);
        boolean removed = set != null && set.remove(other);
        if (removed) save();
        return removed;
    }

    public Set<UUID> trustedBy(UUID owner) {
        return Collections.unmodifiableSet(trusts.getOrDefault(owner, Set.of()));
    }

    // -------------------------------------------------------------- helpers

    public static Location normalize(Location loc) {
        return new Location(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    private static String formatLocation(Location loc) {
        return loc.getWorld().getName() + "," + loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ();
    }

    private static Location parseLocation(String raw) {
        String[] p = raw.split(",");
        if (p.length != 4) return null;
        World world = Bukkit.getWorld(p[0]);
        if (world == null) return null;
        try {
            return new Location(world, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
