package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.KitEditing;
import club.pvp.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class LeaveCommand implements CommandExecutor {

    private final ZenoPvPPlugin plugin;

    public LeaveCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "Players only.");
            return true;
        }
        if (plugin.matches().get(player.getUniqueId()) != null) {
            plugin.matches().forfeit(player);
            return true;
        }
        if (KitEditing.isEditing(player)) {
            KitEditing.restore(player);
            plugin.lobby().giveLobbyItems(player, true);
            Msg.send(player, "§eKit editing cancelled.");
            return true;
        }
        if (plugin.queues().isQueued(player.getUniqueId())) {
            plugin.queues().leaveAll(player.getUniqueId());
            Msg.send(player, "§eYou left all queues.");
            return true;
        }
        if (plugin.lobby().isLobbySet()
                && !plugin.lobby().isLobbyWorld(player.getWorld())) {
            plugin.lobby().toLobby(player);
        }
        return true;
    }
}
