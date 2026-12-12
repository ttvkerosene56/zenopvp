package club.pvp.listener;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.KitEditing;
import club.pvp.util.Items;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

public final class LobbyListener implements Listener {

    private final ZenoPvPPlugin plugin;

    public LobbyListener(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.matches().get(player.getUniqueId()) == null) {
            if (player.getWalkSpeed() < 0.2f) {
                player.setWalkSpeed(0.2f);
            }
            player.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
        }
        event.setJoinMessage("§a[+] §7" + player.getName());
        if (plugin.lobby().isLobbySet()) {
            plugin.lobby().toLobby(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        event.setQuitMessage("§c[-] §7" + event.getPlayer().getName());
        plugin.lobby().allowLobbyItems(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onClearCommand(org.bukkit.event.player.PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("zenopvp.admin")) {
            return;
        }
        String cmd = event.getMessage().toLowerCase(java.util.Locale.ROOT).split(" ")[0]
                .replaceFirst("/", "");
        if (cmd.equals("clear") || cmd.equals("clearinventory") || cmd.endsWith(":clear")
                || cmd.endsWith(":clearinventory")) {
            plugin.lobby().suppressLobbyItems(player.getUniqueId());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (plugin.matches().get(player.getUniqueId()) != null || KitEditing.isEditing(player)) {
            return;
        }
        if (plugin.lobby().isLobbySet()) {
            event.setRespawnLocation(plugin.lobby().lobbySpawn());
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (plugin.matches().get(player.getUniqueId()) == null
                && plugin.lobby().isLobbyWorld(player.getWorld())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        String id = item == null ? null : Items.id(item, ZenoPvPPlugin.ITEM_KEY);
        if (id != null && id.equals("windcharge")) {
            return;
        }
        if (inLobby(player) && !player.hasPermission("zenopvp.admin")) {
            if (event.getAction() == Action.PHYSICAL || id == null) {
                event.setCancelled(true);
                return;
            }
        }
        if (id == null || event.getHand() == org.bukkit.inventory.EquipmentSlot.OFF_HAND
                || KitEditing.isEditing(player)) {
            return;
        }
        if (!plugin.lobby().isLobbyWorld(player.getWorld())) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        switch (id) {
            case "queue" -> plugin.queues().onQueueItem(player);
            case "rankedqueue" -> plugin.queues().onRankedQueueItem(player);
            case "editor" -> plugin.kitEditor().openMenu(player);
            case "party" -> plugin.partyListener().openMenu(player);
            default -> {
            }
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (inLobby(event.getPlayer()) && !event.getPlayer().hasPermission("zenopvp.admin")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (inLobby(event.getPlayer()) && !event.getPlayer().hasPermission("zenopvp.admin")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        if (blockedEntityTouch(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityInteractAt(PlayerInteractAtEntityEvent event) {
        if (blockedEntityTouch(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        if (event.getRemover() instanceof Player player
                && blockedEntityTouch(player, event.getEntity())) {
            event.setCancelled(true);
        }
    }

    private boolean blockedEntityTouch(Player player, Entity entity) {
        if (!inLobby(player) || player.hasPermission("zenopvp.admin")) {
            return false;
        }
        return entity instanceof ItemFrame || entity instanceof GlowItemFrame || entity instanceof ArmorStand;
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (inLobby(player)) {
            event.setCancelled(true);
            return;
        }
        if (plugin.lobby().isLobbyWorld(player.getWorld())
                && Items.id(event.getItemDrop().getItemStack(), ZenoPvPPlugin.ITEM_KEY) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (inLobby(player) && !player.hasPermission("zenopvp.admin")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInvClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!plugin.lobby().isLobbyWorld(player.getWorld())
                || plugin.matches().get(player.getUniqueId()) != null
                || KitEditing.isEditing(player)) {
            return;
        }
        ItemStack current = event.getCurrentItem();
        if (current != null && Items.id(current, ZenoPvPPlugin.ITEM_KEY) != null) {
            event.setCancelled(true);
            return;
        }
        if (inLobby(player) && event.getClickedInventory() == null) {
            event.setCancelled(true);
        }
    }

    private boolean inLobby(Player player) {
        return plugin.lobby().inLobbyRegion(player.getLocation());
    }

    @EventHandler
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player
                && plugin.lobby().isLobbyWorld(player.getWorld())) {
            event.setCancelled(true);
            player.setFoodLevel(20);
        }
    }
}
