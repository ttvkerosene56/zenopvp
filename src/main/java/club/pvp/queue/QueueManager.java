package club.pvp.queue;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.kit.KitCategory;
import club.pvp.kit.KitManager;
import club.pvp.menu.Menu;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class QueueManager {

    private static final List<String> TOP_ROW = List.of(
            "sword", "axe", "mace", "uhc", "nethpot", "pot", "smp");
    private static final List<String> SUB_ORDER = List.of(
            "sub:speed", "sub:diasmp", "sub:bow", "sub:creeper", "sub:bedpvp", "sub:diamondcrystal", "sub:ogv");

    public static List<String> topRow() {
        return TOP_ROW;
    }

    public static List<String> subOrder() {
        return SUB_ORDER;
    }

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, List<String>> soloQueue = new HashMap<>();
    private final Map<UUID, List<String>> rankedQueue = new HashMap<>();
    private final Map<UUID, Integer> pageView = new HashMap<>();
    private final Map<UUID, Boolean> cartHigh = new HashMap<>();
    private static final int CART_HT_ELO = 1500;

    public QueueManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isQueued(UUID player) {
        return hasQueues(soloQueue, player) || hasQueues(rankedQueue, player);
    }

    private boolean hasQueues(Map<UUID, List<String>> pool, UUID player) {
        List<String> kits = pool.get(player);
        return kits != null && !kits.isEmpty();
    }

    public void leaveAll(UUID playerId) {
        soloQueue.remove(playerId);
        rankedQueue.remove(playerId);
    }

    public void onQueueItem(Player player) {
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are already in a match!");
            return;
        }
        openQueueMenu(player, false);
    }

    public void onRankedQueueItem(Player player) {
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are already in a match!");
            return;
        }
        openQueueMenu(player, true);
    }

    public void openQueueMenu(Player player, boolean ranked) {
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are already in a match!");
            return;
        }
        int pageRaw = pageView.getOrDefault(player.getUniqueId(), 0);
        final int page = ranked && pageRaw == 2 ? 0 : pageRaw;
        boolean rankOn = ranked;
        KitManager kits = plugin.kits();
        Menu menu = new Menu(6, ranked ? "§8Ranked Duels" : "§8Queue Duels");
        List<String> mine = (rankOn ? rankedQueue : soloQueue).get(player.getUniqueId());
        if (page == 1) {
            Set<Integer> used = new HashSet<>();
            ItemStack cart = cartIcon(kits, player, mine, rankOn);
            if (cart != null) {
                int slot = freeSlot(used);
                if (slot >= 0) {
                    menu.item(slot, cart);
                }
            }
            for (String name : SUB_ORDER) {
                Kit kit = kits.get(name);
                if (kit == null) {
                    continue;
                }
                int slot = freeSlot(used);
                if (slot < 0) {
                    break;
                }
                menu.item(slot, queueIcon(kits, kit, player, mine, rankOn));
            }
            for (Kit kit : kits.kits().values()) {
                if (!isSubtier(kit)
                        || SUB_ORDER.contains(kit.name().toLowerCase(Locale.ROOT))
                        || kit.name().toLowerCase(Locale.ROOT).startsWith("sub:cart")) {
                    continue;
                }
                int slot = freeSlot(used);
                if (slot < 0) {
                    break;
                }
                menu.item(slot, queueIcon(kits, kit, player, mine, rankOn));
            }
            if (used.isEmpty()) {
                menu.item(0, Items.build(Material.GRAY_DYE, "§7No subtiers yet",
                        List.of("§7Subtier kits will show up here"), null, null));
            }
        } else if (page == 2) {
            Set<Integer> used = new HashSet<>();
            for (Kit kit : kits.kits().values()) {
                if (!isCustom(kit)) {
                    continue;
                }
                int slot = freeSlot(used);
                if (slot < 0) {
                    break;
                }
                menu.item(slot, queueIcon(kits, kit, player, mine, rankOn));
            }
            if (used.isEmpty()) {
                menu.item(0, Items.build(Material.GRAY_DYE, "§d§lKero's Customs — empty",
                        List.of("§7Custom kits will show up here"), null, null));
            }
        } else {
            Set<Integer> used = new HashSet<>();
            Set<String> fixedDisplays = new HashSet<>();
            int topSlot = 0;
            for (String name : TOP_ROW) {
                Kit kit = kits.get(name);
                if (kit == null || kit.name().startsWith("sub:")) {
                    continue;
                }
                fixedDisplays.add(displayKey(kit));
                menu.item(topSlot++, queueIcon(kits, kit, player, mine, rankOn));
            }
            Kit vanilla = kits.get("vanilla");
            if (vanilla == null) {
                vanilla = byDisplay(kits, "vanilla");
            }
            if (vanilla != null && !isSubtier(vanilla) && !isCustom(vanilla)) {
                fixedDisplays.add(displayKey(vanilla));
                menu.item(13, queueIcon(kits, vanilla, player, mine, rankOn));
            }
            Kit spear = kits.get("spearmace");
            if (spear == null) {
                spear = byDisplay(kits, "spear mace");
            }
            if (spear != null && !isSubtier(spear) && !isCustom(spear)) {
                fixedDisplays.add(displayKey(spear));
                menu.item(45, queueIcon(kits, spear, player, mine, rankOn));
            }
            for (Kit kit : kits.kits().values()) {
                String key = kit.name().toLowerCase(Locale.ROOT);
                if (isSubtier(kit) || isCustom(kit) || TOP_ROW.contains(key)
                        || fixedDisplays.contains(displayKey(kit))) {
                    continue;
                }
                int slot = extraSlot(used);
                if (slot < 0) {
                    break;
                }
                menu.item(slot, queueIcon(kits, kit, player, mine, rankOn));
            }
        }
        menu.item(49, discItem(page));
        menu.onClick((event) -> {
            if (event.getSlot() == 49) {
                event.setCancelled(true);
                int next = (page + 1) % 3;
                if (ranked && next == 2) {
                    next = 0;
                }
                pageView.put(player.getUniqueId(), next);
                openQueueMenu(player, ranked);
                return;
            }
            handleQueueClick(player, event, ranked);
        });
        menu.fill(Items.build(Material.GRAY_STAINED_GLASS_PANE, " ", null, null, null));
        menu.open(player);
    }

    private ItemStack cartIcon(KitManager kits, Player player, List<String> mine, boolean rankOn) {
        boolean ht = cartHigh.getOrDefault(player.getUniqueId(), false);
        Kit kit = kits.get(ht ? "sub:cartht" : "sub:cartlt");
        if (kit == null) {
            return null;
        }
        ItemStack icon = kits.iconItem(kit);
        org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
        meta.setDisplayName("§6Cart");
        List<String> lore = new ArrayList<>();
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            lore.add("§cTemporarily disabled");
        } else {
            if (rankOn) {
                lore.add("§7Tier is picked by your ELO:");
                lore.add("§7under §e1500 §7→ §bLT§7, §e1500+ §7→ §bHT");
                lore.add("§7Your ELO: §e" + plugin.elo().rating(player.getUniqueId(), "cart"));
                lore.add("§7In queue: §e" + poolQueued(rankedQueue, "cart"));
                boolean queuedByMe = mine != null && mine.stream().anyMatch(k -> k.equalsIgnoreCase("cart"));
                lore.add(queuedByMe ? "§cClick to leave this queue" : "§aClick to queue");
            } else {
                lore.add(ht ? "§7LT §8| §a§lHT" : "§a§lLT §8| §7HT");
                lore.add("§eRight-click to switch mode");
                lore.add("§7In queue: §e" + poolQueued(soloQueue, kit.name()));
                boolean queuedByMe = mine != null && mine.stream().anyMatch(k -> k.equalsIgnoreCase(kit.name()));
                lore.add(queuedByMe ? "§cClick to leave this queue" : "§aClick to queue");
            }
        }
        meta.setLore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack queueIcon(KitManager kits, Kit kit, Player player, List<String> mine, boolean rankOn) {
        ItemStack icon = kits.iconItem(kit);
        org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            meta.setDisplayName("§7§m" + kit.display());
            meta.setLore(List.of("§cTemporarily disabled"));
            icon.setItemMeta(meta);
            return icon;
        }
        List<String> lore = meta.getLore() == null ? new ArrayList<>() : new ArrayList<>(meta.getLore());
        String key = rankOn ? kit.eloKey() : kit.name();
        lore.add("§7In queue: §e" + poolQueued(rankOn ? rankedQueue : soloQueue, key));
        if (rankOn) {
            lore.add("§7Your ELO: §e" + plugin.elo().rating(player.getUniqueId(), key));
        }
        boolean queuedByMe = mine != null && mine.stream().anyMatch(k -> k.equalsIgnoreCase(key));
        lore.add(queuedByMe ? "§cClick to leave this queue" : "§aClick to queue");
        meta.setLore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private int poolQueued(Map<UUID, List<String>> pool, String kit) {
        int n = 0;
        for (List<String> kits : pool.values()) {
            for (String k : kits) {
                if (k.equalsIgnoreCase(kit)) {
                    n++;
                }
            }
        }
        return n;
    }

    private static String displayKey(Kit kit) {
        return kit.display().toLowerCase(Locale.ROOT).trim();
    }

    private static Kit byDisplay(KitManager kits, String display) {
        for (Kit kit : kits.kits().values()) {
            if (displayKey(kit).equals(display)) {
                return kit;
            }
        }
        return null;
    }

    private int extraSlot(Set<Integer> used) {
        for (int slot = 18; slot <= 44; slot++) {
            if (!used.contains(slot)) {
                used.add(slot);
                return slot;
            }
        }
        return -1;
    }

    private int freeSlot(Set<Integer> used) {
        for (int slot = 0; slot < 54; slot++) {
            if (slot == 13 || slot == 45 || slot == 49 || used.contains(slot)) {
                continue;
            }
            used.add(slot);
            return slot;
        }
        return -1;
    }

    private ItemStack discItem(int page) {
        if (page == 1) {
            return Items.build(Material.MUSIC_DISC_CAT, "§b§lSubTiers",
                    List.of("§7Showing: §bsubtiers",
                            "§eClick to switch to Kero's Customs"), null, null);
        }
        if (page == 2) {
            return Items.build(Material.MUSIC_DISC_CAT, "§d§lKero's Customs",
                    List.of("§7Showing: §dcustom kits",
                            "§eClick to switch to normal gamemodes"), null, null);
        }
        return Items.build(Material.MUSIC_DISC_CAT, "§6§lNormal Gamemodes",
                List.of("§7Showing: §6normal gamemodes",
                        "§eClick to switch to subtiers"), null, null);
    }

    private boolean isSubtier(Kit kit) {
        return kit.isSubtier();
    }

    private boolean isCustom(Kit kit) {
        return kit.isCustom();
    }

    private void handleQueueClick(Player player, InventoryClickEvent event, boolean ranked) {
        event.setCancelled(true);
        ItemStack item = event.getCurrentItem();
        if (item == null) {
            return;
        }
        String displayName = item.hasItemMeta() && item.getItemMeta().hasDisplayName()
                ? item.getItemMeta().getDisplayName().replaceAll("§.", "") : null;
        if (displayName != null && displayName.equalsIgnoreCase("cart")) {
            if (ranked) {
                if (event.getClick().isRightClick()) {
                    Msg.send(player, "§7In ranked, cart tier is picked automatically: §bLT§7 under 1500 ELO, §bHT§7 at 1500+.");
                    return;
                }
                Kit auto = plugin.kits().get(plugin.elo().rating(player.getUniqueId(), "cart") >= CART_HT_ELO
                        ? "sub:cartht" : "sub:cartlt");
                if (auto == null) {
                    return;
                }
                if (!plugin.arenas().hasTemplate(auto.arenaType())) {
                    Msg.send(player, "§cThat gamemode is temporarily disabled.");
                    return;
                }
                player.closeInventory();
                toggleQueue(player, auto, true);
                return;
            }
            Kit cart = plugin.kits().get(cartHigh.getOrDefault(player.getUniqueId(), false)
                    ? "sub:cartht" : "sub:cartlt");
            if (cart == null) {
                return;
            }
            if (event.getClick().isRightClick()) {
                cartHigh.put(player.getUniqueId(), !cartHigh.getOrDefault(player.getUniqueId(), false));
                openQueueMenu(player, ranked);
                return;
            }
            if (!plugin.arenas().hasTemplate(cart.arenaType())) {
                Msg.send(player, "§cThat gamemode is temporarily disabled.");
                return;
            }
            player.closeInventory();
            toggleQueue(player, cart, ranked);
            return;
        }
        String kitName = null;
        for (Kit kit : plugin.kits().kits().values()) {
            if (displayName != null && displayName.equalsIgnoreCase(kit.display())) {
                kitName = kit.name();
                break;
            }
        }
        if (kitName == null) {
            return;
        }
        Kit kit = plugin.kits().get(kitName);
        if (kit == null) {
            return;
        }
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            Msg.send(player, "§cThat gamemode is temporarily disabled.");
            return;
        }
        player.closeInventory();
        toggleQueue(player, kit, ranked);
    }

    public void toggleQueue(Player player, Kit kit) {
        toggleQueue(player, kit, false);
    }

    public void toggleQueue(Player player, Kit kit, boolean ranked) {
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are already in a match!");
            return;
        }
        if (ranked && kit.isCustom()) {
            Msg.send(player, "§cKero's Customs are casual only — queue them in the normal queue.");
            return;
        }
        boolean cart = ranked && kit.name().toLowerCase(Locale.ROOT).startsWith("sub:cart");
        String key = cart ? "cart" : kit.name();
        String label = kit.display() + (ranked ? " §7(Ranked)" : "");
        Map<UUID, List<String>> pool = ranked ? rankedQueue : soloQueue;
        List<String> mine = pool.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>());
        if (mine.removeIf(k -> k.equalsIgnoreCase(key))) {
            if (mine.isEmpty()) {
                pool.remove(player.getUniqueId());
            }
            Msg.send(player, "§eYou left the §6" + label + "§e queue.");
            return;
        }
        for (Map.Entry<UUID, List<String>> e : pool.entrySet()) {
            if (e.getKey().equals(player.getUniqueId())) {
                continue;
            }
            Player other = Bukkit.getPlayer(e.getKey());
            if (other == null || !other.isOnline()) {
                continue;
            }
            if (e.getValue().removeIf(k -> k.equalsIgnoreCase(key))) {
                if (e.getValue().isEmpty()) {
                    pool.remove(e.getKey());
                }
                startMatch(List.of(player.getUniqueId()), List.of(other.getUniqueId()), kit, ranked);
                return;
            }
        }
        mine.add(key);
        Msg.send(player, "§7Queued for §e" + label + "§7 (" + mine.size()
                + " queue" + (mine.size() == 1 ? "" : "s") + "). Waiting for an opponent...");
    }

    private void startMatch(List<UUID> teamA, List<UUID> teamB, Kit kit, boolean ranked) {
        if (!plugin.matches().startMatch(List.of(teamA, teamB), kit, ranked)) {
            for (UUID id : teamA) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    Msg.send(p, "§cThat gamemode is temporarily disabled.");
                }
            }
            for (UUID id : teamB) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    Msg.send(p, "§cThat gamemode is temporarily disabled.");
                }
            }
        }
    }

    public ItemStack rankedQueueItem() {
        return Items.build(Material.GOLDEN_SWORD, "§6§lRanked Duels", List.of("§7Right-click to open",
                "§7the ranked queue", "§7Win and lose ELO in every", "§7ranked 1v1"), "rankedqueue", ZenoPvPPlugin.ITEM_KEY);
    }

    public ItemStack queueItem() {
        return Items.build(Material.IRON_SWORD, "§6§lQueue Duels", List.of("§7Right-click to open",
                "§7the duels queue", "§7Click a gamemode to queue,", "§7click it again to leave"), "queue", ZenoPvPPlugin.ITEM_KEY);
    }
}
