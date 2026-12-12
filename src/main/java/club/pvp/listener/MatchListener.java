package club.pvp.listener;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.KitEditing;
import club.pvp.match.Match;
import club.pvp.util.Items;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class MatchListener implements Listener {

    private final ZenoPvPPlugin plugin;

    public MatchListener(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        Match match = plugin.matches().get(player.getUniqueId());
        if (match == null) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepLevel(true);
        plugin.matches().onDeath(player);
    }

    @EventHandler
    public void onGoldenHead(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getHand() == org.bukkit.inventory.EquipmentSlot.OFF_HAND
                || plugin.matches().get(player.getUniqueId()) == null) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !"goldenhead".equals(Items.id(item, ZenoPvPPlugin.ITEM_KEY))) {
            return;
        }
        event.setCancelled(true);
        item.setAmount(item.getAmount() - 1);
        player.setFoodLevel(Math.min(20, player.getFoodLevel() + 4));
        player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + 9.6f));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 1, false, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, 1, false, true, true));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.matches().onQuit(event.getPlayer());
        plugin.matches().onSpectatorQuit(event.getPlayer());
        plugin.queues().leaveAll(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Match match = plugin.matches().get(player.getUniqueId());
        if (match != null) {
            if (match.isCountingDown()) {
                event.setCancelled(true);
            }
            return;
        }
        if (plugin.lobby().isLobbyWorld(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (plugin.matches().get(player.getUniqueId()) != null
                || KitEditing.isEditing(player)
                || plugin.lobby().isLobbyWorld(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onVoidFall(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (plugin.matches().get(player.getUniqueId()) != null) {
            return;
        }
        if (plugin.lobby().isLobbyWorld(player.getWorld())
                && player.getLocation().getY() < player.getWorld().getMinHeight()) {
            plugin.lobby().toLobby(player);
        }
    }
}
