package dev.relicforge.ability;

import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/** Holds every weapon implementation and runs the shared "use ability" flow. */
public final class WeaponRegistry {

    private final RelicforgePlugin plugin;
    private final Map<RelicType, RelicWeapon> weapons = new EnumMap<>(RelicType.class);
    private Thornwhisper thornwhisper;

    public WeaponRegistry(RelicforgePlugin plugin) {
        this.plugin = plugin;
        register(new Emberfang(plugin));
        register(new Tidecaller(plugin));
        register(new Galeheart(plugin));
        register(new Gravemourn(plugin));
        register(new Stormpiercer(plugin));
        register(new Frostbind(plugin));
        register(new Voidstep(plugin));
        thornwhisper = new Thornwhisper(plugin);
        register(thornwhisper);
    }

    private void register(RelicWeapon weapon) {
        weapons.put(weapon.type(), weapon);
    }

    public RelicWeapon get(RelicType type) {
        return weapons.get(type);
    }

    public Thornwhisper thornwhisper() {
        return thornwhisper;
    }

    public java.util.Collection<RelicWeapon> all() {
        return weapons.values();
    }

    /** The weapon implementation for the relic in the player's main hand, or null. */
    public RelicWeapon held(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        RelicType type = plugin.items().awakenedRelic(hand);
        return type == null ? null : weapons.get(type);
    }

    /** Try to fire ability 1 or 2 of the weapon in the player's main hand. */
    public void use(Player player, int slot) {
        if (!player.hasPermission("relicforge.use")) return;
        RelicWeapon weapon = held(player);
        if (weapon == null) {
            player.sendActionBar(Component.text("Hold a relic weapon to use its abilities.", NamedTextColor.GRAY));
            return;
        }
        RelicType type = weapon.type();
        if (plugin.getConfig().getStringList("disabled-worlds").contains(player.getWorld().getName())) {
            player.sendActionBar(Component.text("Relic abilities are disabled in this world.", NamedTextColor.RED));
            return;
        }
        if (!plugin.getConfig().getBoolean("relics." + type.id() + ".enabled", true)) {
            player.sendActionBar(Component.text(type.displayName() + " has been disabled by an admin.", NamedTextColor.RED));
            return;
        }
        int left = plugin.cooldowns().remaining(player, type, slot);
        String name = slot == 1 ? type.ability1Name() : type.ability2Name();
        if (left > 0) {
            player.sendActionBar(Component.text(name + " is recharging: " + left + "s", NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.5f);
            return;
        }
        boolean fired = slot == 1 ? weapon.ability1(player) : weapon.ability2(player);
        if (fired) {
            plugin.cooldowns().start(player, type, slot);
            player.sendActionBar(Component.text(name + "!", type.color()));
        }
    }

    /** Runs every 10 ticks: held passives and the cooldown action bar. */
    public void tick() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            RelicWeapon weapon = held(player);
            if (weapon == null) continue;
            weapon.onHeldTick(player);
            if (plugin.getConfig().getBoolean("hud.action-bar", true)) {
                player.sendActionBar(hud(player, weapon));
            }
        }
    }

    private Component hud(Player player, RelicWeapon weapon) {
        RelicType type = weapon.type();
        Component bar = Component.text(type.displayName() + "  ", type.color())
                .append(slotText(player, type, 1))
                .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                .append(slotText(player, type, 2));
        String extra = weapon.hudExtra(player);
        if (extra != null) {
            bar = bar.append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(extra, NamedTextColor.WHITE));
        }
        return bar;
    }

    private Component slotText(Player player, RelicType type, int slot) {
        String name = slot == 1 ? type.ability1Name() : type.ability2Name();
        int left = plugin.cooldowns().remaining(player, type, slot);
        return left > 0
                ? Component.text(name + " " + left + "s", NamedTextColor.GRAY)
                : Component.text(name + " READY", NamedTextColor.GREEN);
    }

    public void forget(Player player) {
        for (RelicWeapon w : weapons.values()) w.forget(player);
    }
}
