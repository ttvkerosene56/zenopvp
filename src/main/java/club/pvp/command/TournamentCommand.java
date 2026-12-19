package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.util.Msg;
import club.pvp.vip.Rank;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public final class TournamentCommand implements CommandExecutor, TabCompleter {

    private final ZenoPvPPlugin plugin;

    public TournamentCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean canManage(CommandSender sender) {
        if (sender.isOp() || sender.hasPermission("zenopvp.admin")) {
            return true;
        }
        return sender instanceof Player p
                && plugin.ranks().rank(p.getUniqueId()) == Rank.VIP;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "info";
        switch (sub) {
            case "host" -> {
                if (!canManage(sender)) {
                    Msg.send(sender, "§cOnly VIPs, operators and moderators can host tournaments.");
                    return true;
                }
                if (args.length < 3) {
                    Msg.send(sender, "§cUsage: /tournament host <kit> <size>");
                    return true;
                }
                int size;
                try {
                    size = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    Msg.send(sender, "§cSize must be a number (e.g. 16).");
                    return true;
                }
                plugin.tournaments().host(sender, args[1], size);
            }
            case "start" -> {
                if (!canManage(sender)) {
                    Msg.send(sender, "§cOnly VIPs, operators and moderators can start tournaments.");
                    return true;
                }
                plugin.tournaments().start(sender);
            }
            case "disband" -> {
                if (!canManage(sender)) {
                    Msg.send(sender, "§cOnly VIPs, operators and moderators can disband tournaments.");
                    return true;
                }
                plugin.tournaments().disband(sender);
            }
            case "cancel" -> {
                if (!canManage(sender)) {
                    Msg.send(sender, "§cOnly VIPs, operators and moderators can cancel tournaments.");
                    return true;
                }
                plugin.tournaments().cancel(sender);
            }
            case "broadcast" -> {
                if (!canManage(sender)) {
                    Msg.send(sender, "§cOnly VIPs, operators and moderators can broadcast tournament invites.");
                    return true;
                }
                plugin.tournaments().broadcastJoin(sender);
            }
            case "click" -> {
                if (!(sender instanceof Player player)) {
                    return true;
                }
                if (args.length < 2) {
                    Msg.send(player, "§cYou can only join with the [Click to join] button in the broadcast message.");
                    return true;
                }
                plugin.tournaments().joinClick(player, args[1]);
            }
            case "bracket" -> {
                if (!(sender instanceof Player player)) {
                    Msg.send(sender, "§cIn-game only.");
                    return true;
                }
                plugin.tournaments().openBracket(player);
            }
            case "leave" -> {
                if (!(sender instanceof Player player)) {
                    Msg.send(sender, "§cIn-game only.");
                    return true;
                }
                plugin.tournaments().leave(player);
            }
            default -> plugin.tournaments().info(sender);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("host", "start", "disband", "cancel", "broadcast", "leave", "bracket", "info").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("host")) {
            return plugin.kits().kits().keySet().stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("host")) {
            return List.of("4", "8", "16", "32").stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
