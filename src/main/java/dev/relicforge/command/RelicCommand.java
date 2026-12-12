package dev.relicforge.command;

import dev.relicforge.DataStore;
import dev.relicforge.RelicType;
import dev.relicforge.RelicforgePlugin;
import dev.relicforge.shrine.Ritual;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /relic - info for everyone, management for admins. */
public final class RelicCommand implements TabExecutor {

    private static final List<String> PLAYER_SUBS = List.of("help", "list", "info");
    private static final List<String> ADMIN_SUBS = List.of("give", "core", "shrinecore", "reset", "reload", "shrines");

    private final RelicforgePlugin plugin;

    public RelicCommand(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN_SUBS.contains(sub) && !sender.hasPermission("relicforge.admin")) {
            send(sender, Component.text("You don't have permission to do that.", NamedTextColor.RED));
            return true;
        }
        switch (sub) {
            case "list" -> list(sender);
            case "info" -> info(sender, args);
            case "give" -> give(sender, args);
            case "core" -> giveSimple(sender, args, plugin.items().relicCore(), "Relic Core");
            case "shrinecore" -> giveSimple(sender, args, plugin.items().shrineCore(), "Shrine Core");
            case "reset" -> reset(sender, args);
            case "reload" -> {
                plugin.reloadEverything();
                send(sender, Component.text("Config and recipes reloaded.", NamedTextColor.GREEN));
            }
            case "shrines" -> shrines(sender);
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender s) {
        send(s, Component.text("Relicforge commands:", NamedTextColor.GOLD));
        line(s, "/relic list", "who has awakened which relic");
        line(s, "/relic info <relic>", "abilities and recipe tips for a relic");
        line(s, "/ability1, /ability2", "use abilities (bind them to keys with a mod)");
        line(s, "/trust <player>, /untrust <player>, /trusted", "abilities never hit trusted players");
        if (s.hasPermission("relicforge.admin")) {
            line(s, "/relic give <player> <relic|all> [dormant]", "give relics");
            line(s, "/relic core <player> [amount]", "give Relic Cores");
            line(s, "/relic shrinecore <player> [amount]", "give Shrine Cores");
            line(s, "/relic reset <relic|all>", "mark a relic as unclaimed so it can be crafted again");
            line(s, "/relic shrines", "list every Shrine");
            line(s, "/relic reload", "reload config.yml and recipes.yml");
        }
    }

    private void list(CommandSender s) {
        send(s, Component.text("Relics:", NamedTextColor.GOLD));
        for (RelicType type : RelicType.values()) {
            Component status;
            DataStore.Claim claim = plugin.data().claim(type);
            if (plugin.shrines().isRelicInRitual(type)) {
                status = Component.text("being awakened right now", NamedTextColor.LIGHT_PURPLE);
            } else if (claim != null) {
                status = Component.text("awakened by " + claim.ownerName(), NamedTextColor.RED);
            } else {
                status = Component.text("unclaimed", NamedTextColor.GREEN);
            }
            s.sendMessage(Component.text(" - ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(type.displayName(), type.color()))
                    .append(Component.text(": ", NamedTextColor.DARK_GRAY))
                    .append(status));
        }
    }

    private void info(CommandSender s, String[] args) {
        RelicType type = args.length >= 2 ? RelicType.fromId(args[1]) : null;
        if (type == null) {
            send(s, Component.text("Usage: /relic info <relic>", NamedTextColor.RED));
            return;
        }
        s.sendMessage(Component.text(type.displayName(), type.color()));
        s.sendMessage(Component.text(" Passive - " + type.passiveName() + ": ", NamedTextColor.YELLOW)
                .append(Component.text(type.passiveDesc(), NamedTextColor.GRAY)));
        if (type.isWeapon()) {
            s.sendMessage(Component.text(" Right-click - " + type.ability1Name() + " ("
                    + plugin.cooldowns().baseCooldown(type, 1) + "s): ", NamedTextColor.YELLOW)
                    .append(Component.text(type.ability1Desc(), NamedTextColor.GRAY)));
            s.sendMessage(Component.text(" Sneak + right-click - " + type.ability2Name() + " ("
                    + plugin.cooldowns().baseCooldown(type, 2) + "s): ", NamedTextColor.YELLOW)
                    .append(Component.text(type.ability2Desc(), NamedTextColor.GRAY)));
        } else {
            s.sendMessage(Component.text(" Full set - Shrinebound: survive a lethal hit every few minutes"
                    + " and get shorter ability cooldowns.", NamedTextColor.GRAY));
        }
        s.sendMessage(Component.text(" Craft it in a crafting table (see the recipe book), then awaken it at a Shrine.",
                NamedTextColor.DARK_GRAY));
    }

    private void give(CommandSender s, String[] args) {
        if (args.length < 3) {
            send(s, Component.text("Usage: /relic give <player> <relic|all> [dormant]", NamedTextColor.RED));
            return;
        }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            send(s, Component.text("Player not found.", NamedTextColor.RED));
            return;
        }
        boolean dormant = args.length >= 4 && args[3].equalsIgnoreCase("dormant");
        List<RelicType> types = new ArrayList<>();
        if (args[2].equalsIgnoreCase("all")) {
            types.addAll(List.of(RelicType.values()));
        } else {
            RelicType t = RelicType.fromId(args[2]);
            if (t == null) {
                send(s, Component.text("Unknown relic. Try tab-complete.", NamedTextColor.RED));
                return;
            }
            types.add(t);
        }
        for (RelicType t : types) {
            ItemStack item = dormant ? plugin.items().dormant(t) : plugin.items().awakened(t);
            target.getInventory().addItem(item).values()
                    .forEach(left -> target.getWorld().dropItem(target.getLocation(), left));
        }
        send(s, Component.text("Gave " + types.size() + (dormant ? " dormant" : "") + " relic(s) to "
                + target.getName() + ". (Admin-given relics are not marked as claimed.)", NamedTextColor.GREEN));
    }

    private void giveSimple(CommandSender s, String[] args, ItemStack item, String name) {
        if (args.length < 2) {
            send(s, Component.text("Usage: /relic " + args[0] + " <player> [amount]", NamedTextColor.RED));
            return;
        }
        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            send(s, Component.text("Player not found.", NamedTextColor.RED));
            return;
        }
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
            } catch (NumberFormatException ignored) {
                // keep 1
            }
        }
        item.setAmount(amount);
        target.getInventory().addItem(item).values()
                .forEach(left -> target.getWorld().dropItem(target.getLocation(), left));
        send(s, Component.text("Gave " + amount + "x " + name + " to " + target.getName() + ".", NamedTextColor.GREEN));
    }

    private void reset(CommandSender s, String[] args) {
        if (args.length < 2) {
            send(s, Component.text("Usage: /relic reset <relic|all>", NamedTextColor.RED));
            return;
        }
        if (args[1].equalsIgnoreCase("all")) {
            for (RelicType t : RelicType.values()) plugin.data().unclaim(t);
            send(s, Component.text("Every relic is unclaimed again.", NamedTextColor.GREEN));
            return;
        }
        RelicType t = RelicType.fromId(args[1]);
        if (t == null) {
            send(s, Component.text("Unknown relic.", NamedTextColor.RED));
            return;
        }
        plugin.data().unclaim(t);
        send(s, Component.text(t.displayName() + " is unclaimed and can be crafted again. "
                + "Any existing copy still works.", NamedTextColor.GREEN));
    }

    private void shrines(CommandSender s) {
        if (plugin.data().shrines().isEmpty()) {
            send(s, Component.text("No Shrines have been placed yet.", NamedTextColor.GRAY));
            return;
        }
        send(s, Component.text("Shrines:", NamedTextColor.GOLD));
        for (Location l : plugin.data().shrines()) {
            boolean complete = plugin.shrines().missingPillars(l).isEmpty();
            String ritual = "";
            for (Ritual r : plugin.shrines().activeRituals()) {
                if (r.core().equals(l)) ritual = "  [awakening " + r.type().displayName() + "]";
            }
            s.sendMessage(Component.text(" - " + l.getWorld().getName() + " " + l.getBlockX() + ", " + l.getBlockY()
                    + ", " + l.getBlockZ() + (complete ? "  complete" : "  incomplete") + ritual,
                    complete ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
        }
    }

    private void line(CommandSender s, String cmd, String what) {
        s.sendMessage(Component.text(" " + cmd, NamedTextColor.YELLOW).append(Component.text(" - " + what, NamedTextColor.GRAY)));
    }

    private void send(CommandSender s, Component c) {
        s.sendMessage(plugin.prefix().append(c));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        boolean admin = sender.hasPermission("relicforge.admin");
        if (args.length == 1) {
            out.addAll(PLAYER_SUBS);
            if (admin) out.addAll(ADMIN_SUBS);
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "give", "core", "shrinecore" -> {
                    if (admin) plugin.getServer().getOnlinePlayers().forEach(p -> out.add(p.getName()));
                }
                case "info" -> { for (RelicType t : RelicType.values()) out.add(t.id()); }
                case "reset" -> {
                    if (admin) {
                        out.add("all");
                        for (RelicType t : RelicType.values()) out.add(t.id());
                    }
                }
                default -> { }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give") && admin) {
            out.add("all");
            for (RelicType t : RelicType.values()) out.add(t.id());
        } else if (args.length == 4 && args[0].equalsIgnoreCase("give") && admin) {
            out.add("dormant");
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(prefix));
        return out;
    }
}
