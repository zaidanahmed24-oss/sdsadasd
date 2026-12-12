package dev.relicforge.command;

import dev.relicforge.RelicforgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** /ability1, /ability2, /trust, /untrust, /trusted. */
public final class SmallCommands implements TabExecutor {

    private final RelicforgePlugin plugin;

    public SmallCommands(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        switch (command.getName().toLowerCase()) {
            case "ability1" -> plugin.weapons().use(player, 1);
            case "ability2" -> plugin.weapons().use(player, 2);
            case "trust" -> trust(player, args, true);
            case "untrust" -> trust(player, args, false);
            case "trusted" -> listTrusted(player);
            default -> { return false; }
        }
        return true;
    }

    private void trust(Player player, String[] args, boolean add) {
        if (args.length < 1) {
            msg(player, Component.text("Usage: /" + (add ? "trust" : "untrust") + " <player>", NamedTextColor.RED));
            return;
        }
        Player online = plugin.getServer().getPlayerExact(args[0]);
        OfflinePlayer target = online != null ? online : plugin.getServer().getOfflinePlayerIfCached(args[0]);
        if (target == null) {
            msg(player, Component.text("That player has never joined this server.", NamedTextColor.RED));
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            msg(player, Component.text("You always trust yourself.", NamedTextColor.GRAY));
            return;
        }
        String name = target.getName() == null ? args[0] : target.getName();
        if (add) {
            boolean changed = plugin.data().addTrust(player.getUniqueId(), target.getUniqueId());
            msg(player, Component.text(changed ? "You now trust " + name + ". Your abilities won't hit them."
                    : "You already trust " + name + ".", NamedTextColor.GREEN));
            if (changed && online != null) {
                msg(online, Component.text(player.getName() + " now trusts you.", NamedTextColor.GREEN));
            }
        } else {
            boolean changed = plugin.data().removeTrust(player.getUniqueId(), target.getUniqueId());
            msg(player, Component.text(changed ? "You no longer trust " + name + "."
                    : "You weren't trusting " + name + ".", NamedTextColor.YELLOW));
        }
    }

    private void listTrusted(Player player) {
        List<String> names = new ArrayList<>();
        for (UUID id : plugin.data().trustedBy(player.getUniqueId())) {
            String n = plugin.getServer().getOfflinePlayer(id).getName();
            names.add(n == null ? id.toString().substring(0, 8) : n);
        }
        msg(player, Component.text(names.isEmpty() ? "You don't trust anyone yet. Use /trust <player>."
                : "You trust: " + String.join(", ", names), NamedTextColor.GRAY));
    }

    private void msg(Player p, Component c) {
        p.sendMessage(plugin.prefix().append(c));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        String name = command.getName().toLowerCase();
        if (args.length == 1 && (name.equals("trust") || name.equals("untrust"))) {
            plugin.getServer().getOnlinePlayers().forEach(p -> {
                if (!p.equals(sender) && p.getName().toLowerCase().startsWith(args[0].toLowerCase())) out.add(p.getName());
            });
        }
        return out;
    }
}
