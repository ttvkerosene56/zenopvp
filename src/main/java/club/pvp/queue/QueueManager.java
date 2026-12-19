package club.pvp.queue;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.kit.KitCategory;
import club.pvp.kit.KitManager;
import club.pvp.menu.KitLayout;
import club.pvp.menu.Menu;
import club.pvp.ranked.EloManager;
import club.pvp.ranked.EloTier;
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
            "sub:speed", "sub:diasmp", "sub:bow", "sub:creeper", "sub:ogv", "sub:diamondcrystal");

    public static List<String> topRow() {
        return TOP_ROW;
    }

    public static List<String> subOrder() {
        return SUB_ORDER;
    }

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, List<String>> soloQueue = new HashMap<>();
    private final Map<UUID, List<String>> rankedQueue = new HashMap<>();
    private final Map<UUID, Map<String, Long>> soloJoinedAt = new HashMap<>();
    private final Map<UUID, Map<String, Long>> rankedJoinedAt = new HashMap<>();
    private final Map<UUID, Integer> pageView = new HashMap<>();
    private final Map<UUID, Boolean> cartHigh = new HashMap<>();
    private static final int CART_HT_ELO = 1500;

    public QueueManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::rankedMatchmake, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::queueFeedback, 20L, 20L);
    }

    public boolean isQueued(UUID player) {
        return hasQueues(soloQueue, player) || hasQueues(rankedQueue, player);
    }

    public boolean isQueuedFor(UUID player, String key, boolean ranked) {
        List<String> kits = (ranked ? rankedQueue : soloQueue).get(player);
        return kits != null && kits.stream().anyMatch(k -> k.equalsIgnoreCase(key));
    }

    private boolean hasQueues(Map<UUID, List<String>> pool, UUID player) {
        List<String> kits = pool.get(player);
        return kits != null && !kits.isEmpty();
    }

    public boolean isRankedQueued(UUID player) {
        return hasQueues(rankedQueue, player);
    }

    public void leaveAll(UUID playerId) {
        soloQueue.remove(playerId);
        rankedQueue.remove(playerId);
        soloJoinedAt.remove(playerId);
        rankedJoinedAt.remove(playerId);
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
        final int page = Math.min(Math.max(pageRaw, 0), 1);
        boolean rankOn = ranked;
        KitManager kits = plugin.kits();
        Menu menu = new Menu(KitLayout.ROWS, ranked ? "§fRanked Duels" : "§fQueue Duels");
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
                        || kit.name().toLowerCase(Locale.ROOT).startsWith("sub:cart")
                        || kit.display().toLowerCase(Locale.ROOT).contains("crystal")) {
                    continue;
                }
                int slot = freeSlot(used);
                if (slot < 0) {
                    break;
                }
                menu.item(slot, queueIcon(kits, kit, player, mine, rankOn));
            }
            if (used.isEmpty() && cart == null) {
                menu.item(10, Items.build(Material.GRAY_DYE, "§7No subtiers yet",
                        List.of("§7Subtier kits will show up here"), null, null));
            }
        } else {
            Set<Integer> used = new HashSet<>();
            Set<String> fixedDisplays = new HashSet<>();
            int topSlot = 10;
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
                menu.item(KitLayout.VANILLA_SLOT, queueIcon(kits, vanilla, player, mine, rankOn));
            }
            Kit spear = kits.get("spearmace");
            if (spear == null) {
                spear = byDisplay(kits, "spear mace");
            }
            if (spear != null && !isSubtier(spear) && !isCustom(spear)) {
                fixedDisplays.add(displayKey(spear));
                menu.item(KitLayout.SPEAR_SLOT, queueIcon(kits, spear, player, mine, rankOn));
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
        menu.item(KitLayout.DISC_SLOT, KitLayout.pageDisc(page));
        menu.onClick((event) -> {
            if (event.getSlot() == KitLayout.DISC_SLOT) {
                event.setCancelled(true);
                int next = (page + 1) % 2;
                pageView.put(player.getUniqueId(), next);
                openQueueMenu(player, ranked);
                return;
            }
            handleQueueClick(player, event, ranked);
        });
        KitLayout.frame(menu);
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
        boolean queued = mine != null && mine.stream().anyMatch(k -> k.equalsIgnoreCase(rankOn ? "cart" : kit.name()));
        meta.setDisplayName((ht ? "§bCart §8[§7LT §8| §aHT§8]" : "§bCart §8[§aLT §8| §7HT§8]")
                + (queued ? " §1(Queued)" : ""));
        List<String> lore = new ArrayList<>();
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            lore.add("§cTemporarily disabled");
        } else {
            int active = poolQueued(rankOn ? rankedQueue : soloQueue, rankOn ? "cart" : kit.name());
            if (rankOn) {
                int rating = plugin.elo().rating(player.getUniqueId(), "cart");
                EloTier tier = EloTier.of(rating);
                lore.add("§7Tier: " + tier.tag() + " §8(§b" + rating + " ELO§8)");
                lore.add("§7Tier auto: §bLT §7under 1500, §bHT §7at 1500+");
            } else {
                lore.add("§7Right-click to switch kit");
            }
            lore.add("§a● §f" + active + " §7active players");
        }
        meta.setLore(lore);
        icon.setItemMeta(meta);
        return KitLayout.clean(icon);
    }

    public ItemStack previewIcon(Kit kit) {
        ItemStack icon = plugin.kits().iconItem(kit);
        org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            meta.setDisplayName("§7§m" + kit.display());
            meta.setLore(List.of("§cTemporarily disabled"));
            icon.setItemMeta(meta);
            return KitLayout.clean(icon);
        }
        meta.setDisplayName("§f" + kit.display());
        meta.setLore(List.of("§a● §f" + poolQueued(soloQueue, kit.name()) + " §7active players"));
        icon.setItemMeta(meta);
        return KitLayout.clean(icon);
    }

    private ItemStack queueIcon(KitManager kits, Kit kit, Player player, List<String> mine, boolean rankOn) {
        ItemStack icon = kits.iconItem(kit);
        org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
        if (!plugin.arenas().hasTemplate(kit.arenaType())) {
            meta.setDisplayName("§7§m" + kit.display());
            meta.setLore(List.of("§cTemporarily disabled"));
            icon.setItemMeta(meta);
            return KitLayout.clean(icon);
        }
        String key = rankOn ? kit.eloKey() : kit.name();
        boolean queuedByMe = mine != null && mine.stream().anyMatch(k -> k.equalsIgnoreCase(key));
        meta.setDisplayName("§f" + kit.display() + (queuedByMe ? " §1(Queued)" : ""));
        List<String> lore = new ArrayList<>();
        if (rankOn) {
            int rating = plugin.elo().rating(player.getUniqueId(), kit.eloKey());
            EloTier tier = EloTier.of(rating);
            lore.add("§7Tier: " + tier.tag() + " §8(§b" + rating + " ELO§8)");
            lore.add("§7Match range: §b±150 ELO §8(widens while queued)");
            if (plugin.elo().isPlacement(player.getUniqueId(), kit.eloKey())) {
                lore.add("§7Placements: §f" + plugin.elo().placementsDone(player.getUniqueId(), kit.eloKey())
                        + "§7/§f" + EloManager.PLACEMENT_MATCHES);
            }
        }
        lore.add("§a● §f" + poolQueued(rankOn ? rankedQueue : soloQueue, key) + " §7active players");
        meta.setLore(lore);
        icon.setItemMeta(meta);
        return KitLayout.clean(icon);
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
        return nextSlot(used, KitLayout.EXTRA_SLOTS);
    }

    private int freeSlot(Set<Integer> used) {
        return nextSlot(used, KitLayout.SUBTIER_SLOTS);
    }

    private int nextSlot(Set<Integer> used, List<Integer> slots) {
        for (int slot : slots) {
            if (used.add(slot)) {
                return slot;
            }
        }
        return -1;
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
        if (displayName != null && displayName.endsWith(" (Queued)")) {
            displayName = displayName.substring(0, displayName.length() - " (Queued)".length());
        }
        if (displayName != null && displayName.startsWith("Cart [")) {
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
                toggleQueue(player, auto, true);
                refreshQueue(player, ranked);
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
            toggleQueue(player, cart, ranked);
            refreshQueue(player, ranked);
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
        toggleQueue(player, kit, ranked);
        refreshQueue(player, ranked);
    }

    private void refreshQueue(Player player, boolean ranked) {
        if (plugin.matches().get(player.getUniqueId()) == null) {
            openQueueMenu(player, ranked);
        }
    }

    public void toggleQueue(Player player, Kit kit) {
        toggleQueue(player, kit, false);
    }

    public void toggleQueue(Player player, Kit kit, boolean ranked) {
        if (plugin.matches().isBusy(player.getUniqueId())) {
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
            unmarkJoined(ranked ? rankedJoinedAt : soloJoinedAt, player.getUniqueId(), key);
            Msg.send(player, "§eYou left the §6" + label + "§e queue.");
            return;
        }
        for (Map.Entry<UUID, List<String>> e : pool.entrySet()) {
            if (e.getKey().equals(player.getUniqueId())) {
                continue;
            }
            Player other = Bukkit.getPlayer(e.getKey());
            if (other == null || !other.isOnline() || plugin.matches().isBusy(e.getKey())) {
                continue;
            }
            if (e.getValue().removeIf(k -> k.equalsIgnoreCase(key))) {
                if (ranked) {
                    int mineRating = plugin.elo().rating(player.getUniqueId(), key);
                    int otherRating = plugin.elo().rating(other.getUniqueId(), key);
                    if (Math.abs(mineRating - otherRating) > EloTier.MATCH_RANGE) {
                        e.getValue().add(key);
                        continue;
                    }
                }
                if (e.getValue().isEmpty()) {
                    pool.remove(e.getKey());
                }
                unmarkJoined(ranked ? rankedJoinedAt : soloJoinedAt, e.getKey(), key);
                startMatch(List.of(player.getUniqueId()), List.of(other.getUniqueId()), kit, ranked);
                return;
            }
        }
        mine.add(key);
        markJoined(ranked ? rankedJoinedAt : soloJoinedAt, player.getUniqueId(), key);
        Msg.send(player, "§7Queued for §e" + label + "§7 (" + mine.size()
                + " queue" + (mine.size() == 1 ? "" : "s") + "). Waiting for an opponent...");
        plugin.friends().notifyQueue(player, label);
    }

    private void startMatch(List<UUID> teamA, List<UUID> teamB, Kit kit, boolean ranked) {
        for (UUID id : teamA) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                Msg.actionBar(p, "");
            }
        }
        for (UUID id : teamB) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                Msg.actionBar(p, "");
            }
        }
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

    private void rankedMatchmake() {
        long now = System.currentTimeMillis();
        for (String key : rankedKeys()) {
            UUID[] pair;
            while ((pair = findRankedPair(key, now)) != null) {
                Player a = Bukkit.getPlayer(pair[0]);
                Kit kit = a == null ? null : resolveRankedKit(a, key);
                if (kit == null) {
                    break;
                }
                removeQueued(rankedQueue, pair[0], key);
                removeQueued(rankedQueue, pair[1], key);
                unmarkJoined(rankedJoinedAt, pair[0], key);
                unmarkJoined(rankedJoinedAt, pair[1], key);
                startMatch(List.of(pair[0]), List.of(pair[1]), kit, true);
            }
        }
    }

    private UUID[] findRankedPair(String key, long now) {
        List<UUID> queued = new ArrayList<>();
        for (Map.Entry<UUID, List<String>> e : rankedQueue.entrySet()) {
            if (containsKey(e.getValue(), key) && isOnline(e.getKey())
                    && !plugin.matches().isBusy(e.getKey())) {
                queued.add(e.getKey());
            }
        }
        queued.sort((a, b) -> Long.compare(joinedAt(rankedJoinedAt, b, key), joinedAt(rankedJoinedAt, a, key)));
        for (int i = 0; i < queued.size(); i++) {
            for (int j = i + 1; j < queued.size(); j++) {
                UUID a = queued.get(i);
                UUID b = queued.get(j);
                int diff = Math.abs(plugin.elo().rating(a, key) - plugin.elo().rating(b, key));
                int range = Math.min(currentRange(a, key, now), currentRange(b, key, now));
                if (diff <= range) {
                    return new UUID[]{a, b};
                }
            }
        }
        return null;
    }

    private int currentRange(UUID id, String key, long now) {
        long at = joinedAt(rankedJoinedAt, id, key);
        if (at <= 0) {
            at = now;
        }
        return EloTier.matchRange(at, now);
    }

    private Kit resolveRankedKit(Player player, String key) {
        if (key.equalsIgnoreCase("cart")) {
            return plugin.kits().get(plugin.elo().rating(player.getUniqueId(), "cart") >= CART_HT_ELO
                    ? "sub:cartht" : "sub:cartlt");
        }
        return plugin.kits().get(key);
    }

    private Set<String> rankedKeys() {
        Set<String> keys = new HashSet<>();
        for (List<String> kits : rankedQueue.values()) {
            for (String k : kits) {
                keys.add(k.toLowerCase(Locale.ROOT));
            }
        }
        return keys;
    }

    private void queueFeedback() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            List<String> parts = new ArrayList<>();
            String ranked = feedbackSegment(rankedQueue, rankedJoinedAt, id, true, now);
            if (ranked != null) {
                parts.add(ranked);
            }
            String solo = feedbackSegment(soloQueue, soloJoinedAt, id, false, now);
            if (solo != null) {
                parts.add(solo);
            }
            if (!parts.isEmpty()) {
                Msg.actionBar(player, String.join(" §8| ", parts));
            }
        }
    }

    private String feedbackSegment(Map<UUID, List<String>> pool, Map<UUID, Map<String, Long>> times,
                                   UUID id, boolean ranked, long now) {
        List<String> kits = pool.get(id);
        if (kits == null || kits.isEmpty()) {
            return null;
        }
        String oldestKey = null;
        long oldest = Long.MAX_VALUE;
        for (String k : kits) {
            long at = joinedAt(times, id, k);
            if (at <= 0) {
                at = now;
            }
            if (at < oldest) {
                oldest = at;
                oldestKey = k;
            }
        }
        String label = oldestKey;
        if (oldestKey.equalsIgnoreCase("cart")) {
            label = "Cart";
        } else {
            Kit kit = plugin.kits().get(oldestKey);
            if (kit != null) {
                label = kit.display();
            }
        }
        String wait = formatWait(now - oldest);
        if (ranked) {
            return "§6Ranked §8» §e" + label + " §7· §f" + wait
                    + " §8· §7range §b±" + currentRange(id, oldestKey, now);
        }
        return "§eQueue §8» §e" + label + " §7· §f" + wait;
    }

    private String formatWait(long millis) {
        long seconds = Math.max(0L, millis / 1000);
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private void markJoined(Map<UUID, Map<String, Long>> times, UUID id, String key) {
        times.computeIfAbsent(id, k -> new HashMap<>()).put(key, System.currentTimeMillis());
    }

    private void unmarkJoined(Map<UUID, Map<String, Long>> times, UUID id, String key) {
        Map<String, Long> mine = times.get(id);
        if (mine == null) {
            return;
        }
        mine.keySet().removeIf(k -> k.equalsIgnoreCase(key));
        if (mine.isEmpty()) {
            times.remove(id);
        }
    }

    private long joinedAt(Map<UUID, Map<String, Long>> times, UUID id, String key) {
        Map<String, Long> mine = times.get(id);
        if (mine == null) {
            return 0L;
        }
        for (Map.Entry<String, Long> e : mine.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return 0L;
    }

    private boolean containsKey(List<String> kits, String key) {
        for (String k : kits) {
            if (k.equalsIgnoreCase(key)) {
                return true;
            }
        }
        return false;
    }

    private void removeQueued(Map<UUID, List<String>> pool, UUID id, String key) {
        List<String> kits = pool.get(id);
        if (kits == null) {
            return;
        }
        kits.removeIf(k -> k.equalsIgnoreCase(key));
        if (kits.isEmpty()) {
            pool.remove(id);
        }
    }

    private boolean isOnline(UUID id) {
        Player p = Bukkit.getPlayer(id);
        return p != null && p.isOnline();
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
