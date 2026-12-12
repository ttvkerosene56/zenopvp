package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.util.Msg;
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

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "info";
        switch (sub) {
            case "join" -> {
                if (!(sender instanceof Player player)) {
                    Msg.send(sender, "§cIn-game only.");
                    return true;
                }
                plugin.tournaments().join(player);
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
            return List.of("join", "leave", "info").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
