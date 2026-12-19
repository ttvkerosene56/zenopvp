package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.match.MatchManager;
import club.pvp.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class RematchCommand implements CommandExecutor {

    private final ZenoPvPPlugin plugin;

    public RematchCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "Players only.");
            return true;
        }
        MatchManager.LastMatch last = plugin.matches().lastMatch(player.getUniqueId());
        if (last == null) {
            Msg.send(player, "§cNo recent match to rematch.");
            return true;
        }
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are in a match!");
            return true;
        }
        Kit kit = plugin.kits().get(last.kitName());
        if (kit == null) {
            Msg.send(player, "§cThat kit no longer exists.");
            return true;
        }
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            Msg.send(player, "§cThat gamemode is temporarily disabled.");
            return true;
        }
        String key = last.ranked() && kit.name().toLowerCase(Locale.ROOT).startsWith("sub:cart")
                ? "cart" : kit.name();
        if (plugin.queues().isQueuedFor(player.getUniqueId(), key, last.ranked())) {
            Msg.send(player, "§eYou are already queued for that gamemode.");
            return true;
        }
        plugin.queues().toggleQueue(player, kit, last.ranked());
        return true;
    }
}
