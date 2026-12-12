package club.pvp.listener;

import club.pvp.PvpClubPlugin;
import club.pvp.vip.Rank;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class ChatListener implements Listener {

    private final PvpClubPlugin plugin;

    public ChatListener(PvpClubPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        boolean admin = player.isOp() || player.hasPermission("pvpclub.admin");
        boolean vip = plugin.ranks().rank(player.getUniqueId()) == Rank.VIP;
        event.renderer((source, displayName, message, viewer) -> {
            Component name = displayName;
            Component body = message;
            if (admin) {
                name = name.color(NamedTextColor.LIGHT_PURPLE);
                body = body.decorate(TextDecoration.BOLD);
            } else if (vip) {
                name = name.color(NamedTextColor.AQUA);
            } else {
                body = body.color(NamedTextColor.GRAY);
            }
            return name.append(Component.text(": ")).append(body);
        });
    }
}
