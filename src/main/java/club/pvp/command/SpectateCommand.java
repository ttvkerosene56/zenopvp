package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public final class SpectateCommand implements CommandExecutor, TabCompleter {

    private final ZenoPvPPlugin plugin;

    public SpectateCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length != 1) {
            Msg.send(player, "§cUsage: /" + label + " <ign>");
            return true;
        }
        plugin.matches().spectate(player, args[0]);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !(sender instanceof Player player)) {
            return List.of();
        }
        return plugin.matches().spectateTargets(player).stream()
                .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase()))
                .toList();
    }
}
