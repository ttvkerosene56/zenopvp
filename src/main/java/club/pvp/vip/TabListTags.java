package club.pvp.vip;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class TabListTags implements Listener {

    private final ZenoPvPPlugin plugin;

    public TabListTags(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    public void apply(Player player) {
        String name = player.getName();
        if (player.isOp() || player.hasPermission("zenopvp.admin")) {
            player.setPlayerListName("§5§lADMIN §5" + name);
        } else if (plugin.ranks().rank(player.getUniqueId()) == Rank.VIP) {
            player.setPlayerListName("§bVIP §b" + name);
        } else {
            player.setPlayerListName("§f" + name);
        }
    }
}
