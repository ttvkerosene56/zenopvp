package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.KitEditing;
import club.pvp.match.Match;
import club.pvp.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class LeaveCommand implements CommandExecutor {

    private static final long RANKED_CONFIRM_MILLIS = 15_000L;

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Long> rankedConfirmAt = new HashMap<>();

    public LeaveCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "Players only.");
            return true;
        }
        UUID id = player.getUniqueId();
        Match match = plugin.matches().get(id);
        if (match != null) {
            if (match.isRanked() && !rankedConfirmed(player)) {
                Msg.send(player, "§cRanked match: use /leave again within 15s to forfeit and lose ELO.");
                return true;
            }
            rankedConfirmAt.remove(id);
            plugin.matches().forfeit(player);
            return true;
        }
        if (KitEditing.isEditing(player)) {
            KitEditing.restore(player);
            plugin.lobby().giveLobbyItems(player, true);
            Msg.send(player, "§eKit editing cancelled.");
            return true;
        }
        if (plugin.queues().isQueued(id)) {
            if (plugin.queues().isRankedQueued(id) && !rankedConfirmed(player)) {
                Msg.send(player, "§cRanked queue: use /leave again within 15s to confirm leaving.");
                return true;
            }
            rankedConfirmAt.remove(id);
            plugin.queues().leaveAll(id);
            Msg.send(player, "§eYou left all queues.");
            return true;
        }
        if (plugin.lobby().isLobbySet()
                && !plugin.lobby().isLobbyWorld(player.getWorld())) {
            plugin.lobby().toLobby(player);
        }
        return true;
    }

    private boolean rankedConfirmed(Player player) {
        long now = System.currentTimeMillis();
        Long at = rankedConfirmAt.get(player.getUniqueId());
        if (at != null && now - at <= RANKED_CONFIRM_MILLIS) {
            return true;
        }
        rankedConfirmAt.put(player.getUniqueId(), now);
        return false;
    }
}
