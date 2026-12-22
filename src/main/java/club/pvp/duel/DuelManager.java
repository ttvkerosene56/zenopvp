package club.pvp.duel;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.menu.KitLayout;
import club.pvp.menu.Menu;
import club.pvp.queue.QueueManager;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DuelManager implements Listener {

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Request> requests = new HashMap<>();

    private static final class Request {
        final UUID challenger;
        final String kitName;
        final int firstTo;
        final long created;

        Request(UUID challenger, String kitName, int firstTo) {
            this.challenger = challenger;
            this.kitName = kitName;
            this.firstTo = firstTo;
            this.created = System.currentTimeMillis();
        }
    }

    public DuelManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public void openDuelMenu(Player challenger, Player target) {
        if (plugin.matches().get(challenger.getUniqueId()) != null) {
            Msg.send(challenger, "§cYou are already in a match!");
            return;
        }
        Menu menu = new Menu(KitLayout.ROWS, "§fDuel §7→ §e" + target.getName());
        Map<Integer, Kit> bySlot = new HashMap<>();
        Set<String> placed = new HashSet<>();
        int topSlot = 10;
        for (String name : QueueManager.topRow()) {
            Kit kit = plugin.kits().get(name);
            if (kit == null || kit.name().startsWith("sub:")) {
                continue;
            }
            placed.add(displayKey(kit));
            bySlot.put(topSlot, kit);
            menu.item(topSlot++, duelIcon(kit));
        }
        Kit vanilla = plugin.kits().get("vanilla");
        if (vanilla == null) {
            vanilla = plugin.kits().byDisplay("vanilla");
        }
        if (vanilla != null && !vanilla.isSubtier() && !vanilla.isCustom()) {
            placed.add(displayKey(vanilla));
            bySlot.put(KitLayout.VANILLA_SLOT, vanilla);
            menu.item(KitLayout.VANILLA_SLOT, duelIcon(vanilla));
        }
        Kit spear = plugin.kits().get("spearmace");
        if (spear == null) {
            spear = plugin.kits().byDisplay("spear mace");
        }
        if (spear != null && !spear.isSubtier() && !spear.isCustom()) {
            placed.add(displayKey(spear));
            bySlot.put(KitLayout.SPEAR_SLOT, spear);
            menu.item(KitLayout.SPEAR_SLOT, duelIcon(spear));
        }
        int extraIdx = 0;
        for (Kit kit : plugin.kits().kits().values()) {
            if (kit.isSubtier() || kit.isCustom() || placed.contains(displayKey(kit))) {
                continue;
            }
            if (extraIdx >= KitLayout.EXTRA_SLOTS.size()) {
                break;
            }
            int slot = KitLayout.EXTRA_SLOTS.get(extraIdx++);
            bySlot.put(slot, kit);
            menu.item(slot, duelIcon(kit));
        }
        menu.item(KitLayout.DISC_SLOT, Items.build(Material.BARRIER, "§cDueling §e" + target.getName(),
                List.of("§7Left-click a gamemode to duel", "§7Right-click to pick the round count"), null, null));
        menu.onClick((event) -> handleClick(challenger, target, event, bySlot));
        KitLayout.frame(menu);
        menu.open(challenger);
    }

    private static String displayKey(Kit kit) {
        return kit.display().toLowerCase(java.util.Locale.ROOT).trim();
    }

    private ItemStack duelIcon(Kit kit) {
        ItemStack icon = plugin.kits().iconItem(kit);
        org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            meta.setDisplayName("§7§m" + kit.display());
            meta.setLore(List.of("§cTemporarily disabled"));
            icon.setItemMeta(meta);
            return icon;
        }
        meta.setLore(List.of(
                "§7First to: §e" + kit.firstTo(),
                "§eLeft-click to duel",
                "§eRight-click to pick the round count"));
        icon.setItemMeta(meta);
        return KitLayout.clean(icon);
    }

    private void handleClick(Player challenger, Player target, org.bukkit.event.inventory.InventoryClickEvent event,
            Map<Integer, Kit> bySlot) {
        event.setCancelled(true);
        Kit kit = bySlot.get(event.getSlot());
        if (kit == null) {
            return;
        }
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            Msg.send(challenger, "§cThat gamemode is temporarily disabled.");
            return;
        }
        if (event.getClick().isRightClick()) {
            openAnvil(challenger, target, kit);
            return;
        }
        challenger.closeInventory();
        sendRequest(challenger, target, kit, kit.firstTo());
    }

    private void openAnvil(Player challenger, Player target, Kit kit) {
        Menu menu = new Menu(InventoryType.ANVIL, "§8First to");
        menu.item(0, Items.build(Material.NAME_TAG, "§e" + kit.firstTo(), null, null, null));
        menu.onClick((event) -> {
            event.setCancelled(true);
            if (event.getSlot() != 2
                    || !(event.getInventory() instanceof AnvilInventory anvil)) {
                return;
            }
            String text = null;
            ItemStack result = event.getCurrentItem();
            if (result != null && result.hasItemMeta()) {
                text = result.getItemMeta().getDisplayName();
            }
            if (text == null) {
                text = anvil.getRenameText();
            }
            int ft = kit.firstTo();
            if (text != null && !text.isBlank()) {
                try {
                    ft = Integer.parseInt(ChatColor.stripColor(text).trim());
                } catch (NumberFormatException ignored) {
                }
            }
            ft = Math.max(1, Math.min(plugin.settings().duelMaxFirstTo(), ft));
            challenger.closeInventory();
            sendRequest(challenger, target, kit, ft);
        });
        menu.open(challenger);
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!(event.getInventory().getHolder() instanceof Menu)) {
            return;
        }
        AnvilInventory anvil = event.getInventory();
        ItemStack input = anvil.getItem(0);
        if (input == null || input.getType() != Material.NAME_TAG) {
            return;
        }
        String text = anvil.getRenameText();
        ItemStack result = input.clone();
        ItemMeta meta = result.getItemMeta();
        meta.setDisplayName(text == null ? "" : text);
        result.setItemMeta(meta);
        event.setResult(result);
        anvil.setRepairCost(0);
    }

    public void sendRequest(Player challenger, Player target, Kit kit, int firstTo) {
        if (target == null || !target.isOnline()) {
            Msg.send(challenger, "§cThat player is not online.");
            return;
        }
        if (target.getUniqueId().equals(challenger.getUniqueId())) {
            Msg.send(challenger, "§cYou cannot duel yourself.");
            return;
        }
        if (plugin.matches().get(challenger.getUniqueId()) != null
                || plugin.matches().get(target.getUniqueId()) != null) {
            Msg.send(challenger, "§cOne of you is already in a match.");
            return;
        }
        requests.put(target.getUniqueId(), new Request(challenger.getUniqueId(), kit.name(), firstTo));
        String challengerName = challenger.getName();
        target.sendMessage(Component.text(challengerName + " has challenged you to "
                                        + kit.display() + " (first to " + firstTo + ")! ",
                                NamedTextColor.YELLOW)
                .append(Component.text("[Accept]", NamedTextColor.GREEN, TextDecoration.BOLD)
                        .hoverEvent(HoverEvent.showText(
                                Component.text("Accept the duel", NamedTextColor.GREEN)))
                        .clickEvent(ClickEvent.runCommand("/duelaccept " + challengerName)))
                .append(Component.text("  "))
                .append(Component.text("[Deny]", NamedTextColor.RED, TextDecoration.BOLD)
                        .hoverEvent(HoverEvent.showText(
                                Component.text("Deny the duel", NamedTextColor.RED)))
                        .clickEvent(ClickEvent.runCommand("/dueldeny " + challengerName))));
        Msg.send(challenger, "§aDuel request sent to §e" + target.getName() + "§a.");
    }

    public void accept(Player target, String challengerName) {
        Request request = requests.remove(target.getUniqueId());
        if (request == null) {
            Msg.send(target, "§cYou have no duel request.");
            return;
        }
        Player challenger = Bukkit.getPlayer(request.challenger);
        if (challenger == null || !challenger.getName().equalsIgnoreCase(challengerName)) {
            Msg.send(target, "§cThat duel request is no longer valid.");
            return;
        }
        if (System.currentTimeMillis() - request.created
                > plugin.settings().duelExpirySeconds() * 1000L) {
            Msg.send(target, "§cThat duel request expired.");
            return;
        }
        if (plugin.matches().get(challenger.getUniqueId()) != null
                || plugin.matches().get(target.getUniqueId()) != null) {
            Msg.send(target, "§cOne of you is already in a match.");
            return;
        }
        Kit kit = plugin.kits().get(request.kitName);
        if (kit == null || !plugin.arenas().hasTemplate(kit.arenaType())) {
            Msg.send(target, "§cThat gamemode is temporarily disabled.");
            return;
        }
        boolean started = plugin.matches().startMatch(
                List.of(List.of(challenger.getUniqueId()), List.of(target.getUniqueId())),
                kit, false, request.firstTo);
        if (!started) {
            Msg.send(target, "§cCould not start the duel. No free arena right now.");
            Msg.send(challenger, "§cThe duel could not start. No free arena right now.");
        }
    }

    public void deny(Player target, String challengerName) {
        Request request = requests.remove(target.getUniqueId());
        if (request == null) {
            Msg.send(target, "§cYou have no duel request.");
            return;
        }
        Player challenger = Bukkit.getPlayer(request.challenger);
        if (challenger != null && challenger.getName().equalsIgnoreCase(challengerName)) {
            Msg.send(challenger, "§e" + target.getName() + " §cdenied your duel request.");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        requests.remove(id);
        requests.values().removeIf(r -> r.challenger.equals(id));
    }
}
