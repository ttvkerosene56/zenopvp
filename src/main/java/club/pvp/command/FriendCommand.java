package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.util.Msg;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class FriendCommand implements CommandExecutor, TabCompleter {

    private final ZenoPvPPlugin plugin;

    public FriendCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "Players only.");
            return true;
        }
        if (args.length == 0) {
            Msg.send(player, "§eUsage: /friend <add|remove|list> [player]");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add" -> add(player, args);
            case "remove" -> remove(player, args);
            case "list" -> list(player);
            default -> Msg.send(player, "§eUsage: /friend <add|remove|list> [player]");
        }
        return true;
    }

    private void add(Player player, String[] args) {
        if (args.length < 2) {
            Msg.send(player, "§cUsage: /friend add <player>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (!target.hasPlayedBefore() && target.getName() == null) {
            Msg.send(player, "§cNo player named §e" + args[1] + "§c has played here.");
            return;
        }
        String name = target.getName() != null ? target.getName() : args[1];
        if (plugin.friends().add(player.getUniqueId(), target.getUniqueId(), name)) {
            Msg.send(player, "§aAdded §e" + name + " §ato your friends.");
        } else {
            Msg.send(player, "§cYou cannot add yourself or a friend you already have.");
        }
    }

    private void remove(Player player, String[] args) {
        if (args.length < 2) {
            Msg.send(player, "§cUsage: /friend remove <player>");
            return;
        }
        for (Map.Entry<UUID, String> e : plugin.friends().friends(player.getUniqueId()).entrySet()) {
            if (e.getValue().equalsIgnoreCase(args[1])) {
                plugin.friends().remove(player.getUniqueId(), e.getKey());
                Msg.send(player, "§eRemoved §f" + e.getValue() + " §efrom your friends.");
                return;
            }
        }
        Msg.send(player, "§c\"" + args[1] + "\" is not in your friends list.");
    }

    private void list(Player player) {
        Map<UUID, String> friends = plugin.friends().friends(player.getUniqueId());
        if (friends.isEmpty()) {
            Msg.send(player, "§7You have no friends yet. §e/friend add <player>");
            return;
        }
        Msg.send(player, "§eFriends §7(" + friends.size() + "):");
        for (Map.Entry<UUID, String> e : friends.entrySet()) {
            Player online = Bukkit.getPlayer(e.getKey());
            boolean isOnline = online != null && online.isOnline();
            String status = isOnline ? "§a[online]" : "§8[offline]";
            String queueing = isOnline && plugin.queues().isQueued(e.getKey()) ? " §e(queueing)" : "";
            TextComponent line = new TextComponent(Msg.PREFIX + "§f" + e.getValue() + " " + status + queueing + " ");
            if (isOnline) {
                TextComponent invite = new TextComponent("§a§n[Invite]");
                invite.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        "/party invite " + e.getValue()));
                invite.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        TextComponent.fromLegacyText("§aInvite §e" + e.getValue() + " §ato your party")));
                line.addExtra(invite);
            }
            player.spigot().sendMessage(line);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("add", "remove", "list").stream()
                    .filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
