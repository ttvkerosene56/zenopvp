package club.pvp.command;

import club.pvp.PvpClubPlugin;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class DuelCommand implements CommandExecutor {

    private final PvpClubPlugin plugin;

    public DuelCommand(PvpClubPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "Players only.");
            return true;
        }
        switch (command.getName().toLowerCase(java.util.Locale.ROOT)) {
            case "duel" -> {
                if (args.length < 1) {
                    Msg.send(player, "§cUsage: /duel <ign>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    Msg.send(player, "§cThat player is not online.");
                    return true;
                }
                if (target.getUniqueId().equals(player.getUniqueId())) {
                    Msg.send(player, "§cYou cannot duel yourself.");
                    return true;
                }
                plugin.duels().openDuelMenu(player, target);
            }
            case "duelaccept" -> {
                if (plugin.matches().get(player.getUniqueId()) != null) {
                    Msg.send(player, "§cYou are already in a match!");
                    return true;
                }
                if (args.length < 1) {
                    Msg.send(player, "§cUsage: /duelaccept <ign>");
                    return true;
                }
                plugin.duels().accept(player, args[0]);
            }
            case "dueldeny" -> {
                if (args.length < 1) {
                    Msg.send(player, "§cUsage: /dueldeny <ign>");
                    return true;
                }
                plugin.duels().deny(player, args[0]);
            }
            default -> {
            }
        }
        return true;
    }
}
