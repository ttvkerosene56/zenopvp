package club.pvp.kit;

import club.pvp.ZenoPvPPlugin;
import club.pvp.menu.KitLayout;
import club.pvp.menu.Menu;
import club.pvp.queue.QueueManager;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import club.pvp.vip.Cosmetics;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class KitEditorListener implements Listener {

    private static final int CONTENT_SLOTS = 36;
    private static final int ARMOR_HELMET = 45;
    private static final int ARMOR_CHEST = 46;
    private static final int ARMOR_LEGS = 47;
    private static final int ARMOR_BOOTS = 48;
    private static final int CANCEL_SLOT = 49;
    private static final int TRIM_SLOT = 50;
    private static final int SAVE_SLOT = 51;
    private static final int SHIELD_SLOT = 52;
    private static final int RESET_SLOT = 53;
    private static final String TRIM_TITLE = "§dArmor Trims";
    private static final Material FILLER = Material.GRAY_STAINED_GLASS_PANE;

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, int[]> pendingTrims = new HashMap<>();
    private final Map<UUID, Integer> pendingShield = new HashMap<>();
    private final Map<UUID, Boolean> editorCartHigh = new HashMap<>();
    private final Map<UUID, Kit> editorKit = new HashMap<>();

    public KitEditorListener(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public void openMenu(Player player) {
        if (KitEditing.isEditing(player)) {
            Msg.send(player, "§cFinish editing first (Save or Cancel in the editor).");
            return;
        }
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are in a match!");
            return;
        }
        if (plugin.queues().isQueued(player.getUniqueId())) {
            Msg.send(player, "§cLeave the queue before editing kits.");
            return;
        }
        openSelect(player, 0);
    }

    private void openSelect(Player player, int pageRaw) {
        final int page;
        if (pageRaw < 0 || pageRaw > 1) {
            page = 0;
        } else {
            page = pageRaw;
        }
        Menu menu = new Menu(KitLayout.ROWS, "§9⚒ Select Kit");
        final int[] cartSlot = {-1};
        String editLore = "§eClick to edit your own loadout";
        Map<Integer, Kit> bySlot = new HashMap<>();
        Set<Integer> used = new HashSet<>();
        Set<String> placed = new HashSet<>();
        if (page == 1) {
            Kit cartlt = plugin.kits().get("sub:cartlt");
            Kit cartht = plugin.kits().get("sub:cartht");
            if (cartlt != null) {
                placed.add(displayKey(cartlt));
            }
            if (cartht != null) {
                placed.add(displayKey(cartht));
            }
            if (cartlt != null || cartht != null) {
                for (int slot : KitLayout.SUBTIER_SLOTS) {
                    if (!used.contains(slot)) {
                        used.add(slot);
                        cartSlot[0] = slot;
                        menu.item(slot, editorCartIcon(
                                editorCartHigh.getOrDefault(player.getUniqueId(), false), editLore));
                        break;
                    }
                }
            }
            for (String name : QueueManager.subOrder()) {
                placeSelect(bySlot, used, placed, menu, plugin.kits().get(name), editLore);
            }
            for (Kit kit : plugin.kits().kits().values()) {
                if (!kit.isSubtier()
                        || kit.name().toLowerCase(java.util.Locale.ROOT).startsWith("sub:cart")
                        || kit.display().toLowerCase(java.util.Locale.ROOT).contains("crystal")) {
                    continue;
                }
                placeSelect(bySlot, used, placed, menu, kit, editLore);
            }
        } else {
            int topSlot = 10;
            for (String name : QueueManager.topRow()) {
                Kit kit = plugin.kits().get(name);
                if (kit == null || kit.name().startsWith("sub:")) {
                    continue;
                }
                placed.add(displayKey(kit));
                bySlot.put(topSlot, kit);
                menu.item(topSlot, selectIcon(kit, editLore));
                topSlot++;
            }
            Kit vanilla = plugin.kits().get("vanilla");
            if (vanilla == null) {
                vanilla = plugin.kits().byDisplay("vanilla");
            }
            if (vanilla != null && !vanilla.isSubtier() && !vanilla.isCustom()) {
                placed.add(displayKey(vanilla));
                bySlot.put(KitLayout.VANILLA_SLOT, vanilla);
                menu.item(KitLayout.VANILLA_SLOT, selectIcon(vanilla, editLore));
            }
            Kit spear = plugin.kits().get("spearmace");
            if (spear == null) {
                spear = plugin.kits().byDisplay("spear mace");
            }
            if (spear != null && !spear.isSubtier() && !spear.isCustom()) {
                placed.add(displayKey(spear));
                bySlot.put(KitLayout.SPEAR_SLOT, spear);
                menu.item(KitLayout.SPEAR_SLOT, selectIcon(spear, editLore));
            }
            for (Kit kit : plugin.kits().kits().values()) {
                if (!kit.isSubtier() && !kit.isCustom() && !placed.contains(displayKey(kit))) {
                    placeSelect(bySlot, used, placed, menu, kit, editLore);
                }
            }
        }
        menu.item(KitLayout.DISC_SLOT, KitLayout.pageDisc(page));
        menu.onClick((event) -> {
            if (event.getSlot() == KitLayout.DISC_SLOT) {
                event.setCancelled(true);
                openSelect(player, (page + 1) % 2);
                return;
            }
            if (event.getSlot() == cartSlot[0]) {
                event.setCancelled(true);
                boolean high = editorCartHigh.getOrDefault(player.getUniqueId(), false);
                if (event.getClick().isRightClick()) {
                    editorCartHigh.put(player.getUniqueId(), !high);
                    openSelect(player, 1);
                } else {
                    player.closeInventory();
                    Kit target = plugin.kits().get(high ? "sub:cartht" : "sub:cartlt");
                    if (target != null) {
                        openEditor(player, target);
                    }
                }
                return;
            }
            Kit selected = bySlot.get(event.getSlot());
            if (selected != null) {
                player.closeInventory();
                openEditor(player, selected);
            }
        });
        KitLayout.frame(menu);
        menu.open(player);
    }

    private void placeSelect(Map<Integer, Kit> bySlot, Set<Integer> used, Set<String> placed,
            Menu menu, Kit kit, String editLore) {
        if (kit == null || placed.contains(displayKey(kit))) {
            return;
        }
        for (int slot : kit.isSubtier() ? KitLayout.SUBTIER_SLOTS : KitLayout.EXTRA_SLOTS) {
            if (used.contains(slot)) {
                continue;
            }
            used.add(slot);
            placed.add(displayKey(kit));
            bySlot.put(slot, kit);
            menu.item(slot, selectIcon(kit, editLore));
            return;
        }
    }

    private ItemStack selectIcon(Kit kit, String editLore) {
        ItemStack icon = plugin.kits().iconItem(kit);
        ItemMeta meta = icon.getItemMeta();
        meta.setLore(List.of(editLore));
        icon.setItemMeta(meta);
        return KitLayout.clean(icon);
    }

    private ItemStack editorCartIcon(boolean high, String editLore) {
        Kit kit = plugin.kits().get(high ? "sub:cartht" : "sub:cartlt");
        if (kit == null) {
            return null;
        }
        ItemStack icon = plugin.kits().iconItem(kit);
        org.bukkit.inventory.meta.ItemMeta meta = icon.getItemMeta();
        meta.setDisplayName(high ? "§bCart §8[§7LT §8| §aHT§8]" : "§bCart §8[§aLT §8| §7HT§8]");
        meta.setLore(List.of("§7Right-click to switch kit", editLore));
        icon.setItemMeta(meta);
        return KitLayout.clean(icon);
    }

    private static String displayKey(Kit kit) {
        return kit.display().toLowerCase(java.util.Locale.ROOT).trim();
    }

    private void openEditor(Player player, Kit kit) {
        if (plugin.matches().get(player.getUniqueId()) != null
                || plugin.queues().isQueued(player.getUniqueId())) {
            Msg.send(player, "§cYou cannot edit kits right now.");
            return;
        }
        if (!KitEditing.isEditing(player)) {
            KitEditing.begin(player, kit.name());
        }

        Menu editor = new Menu(6, "§8Kit Editor §7(" + kit.name() + "§7)", true);
        ItemStack[] contents = plugin.playerKits().contents(player.getUniqueId(), kit);
        for (int i = 0; i < CONTENT_SLOTS; i++) {
            if (contents[i] != null) {
                editor.item(i, contents[i].clone());
            }
        }
        ItemStack[] armor = kit.armor();
        if (armor[0] != null) {
            editor.item(ARMOR_HELMET, armor[0].clone());
        }
        if (armor[1] != null) {
            editor.item(ARMOR_CHEST, armor[1].clone());
        }
        if (armor[2] != null) {
            editor.item(ARMOR_LEGS, armor[2].clone());
        }
        if (armor[3] != null) {
            editor.item(ARMOR_BOOTS, armor[3].clone());
        }
        editor.fill(Items.build(FILLER, " ", null, null, null));
        editor.item(CANCEL_SLOT, Items.build(Material.BARRIER, "§c§lCancel",
                List.of("§7Discard changes"), "editor_cancel", ZenoPvPPlugin.ITEM_KEY));
        editor.item(SAVE_SLOT, Items.build(Material.LIME_DYE, "§a§lSave Kit",
                List.of("§7Save your own loadout"),
                "editor_save", ZenoPvPPlugin.ITEM_KEY));
        pendingTrims.computeIfAbsent(player.getUniqueId(),
                uid -> plugin.playerKits().trims(uid, kit.name()));
        pendingShield.computeIfAbsent(player.getUniqueId(),
                uid -> plugin.playerKits().shieldIndex(uid, kit.name()));
        editorKit.put(player.getUniqueId(), kit);
        if (plugin.vip().canUseCosmetics(player)) {
            editor.item(TRIM_SLOT, Items.build(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, "§d§lArmor Trims",
                    List.of("§7Click to open the §etrim menu"), null, null));
            editor.item(SHIELD_SLOT, shieldButton(player));
        } else {
            editor.item(TRIM_SLOT, lockedButton("Armor Trims"));
            editor.item(SHIELD_SLOT, lockedButton("Shield Design"));
        }
        editor.item(RESET_SLOT, Items.build(Material.RED_WOOL, "§c§lReset to Default",
                List.of("§7Go back to the default kit layout"), "editor_reset", ZenoPvPPlugin.ITEM_KEY));

        int[] trims = pendingTrims.get(player.getUniqueId());
        if (trims != null && plugin.vip().canUseCosmetics(player)) {
            refreshTrimLore(editor.getInventory(), trims);
        }
        editor.open(player);
        plugin.getLogger().info("[debug] editor opened for " + player.getName() + " kit=" + kit.name());
        Msg.send(player, "§7Editing §e" + kit.name() + "§7. Rearrange the kit's own items, "
                + "then click §aSave Kit§7.");
    }

    private void handleEditorClick(Player player, Kit kit, InventoryClickEvent event) {
        int slot = event.getSlot();
        ItemStack cursor = event.getCursor();
        if (cursor != null && cursor.getType() == FILLER) {
            event.setCancelled(true);
            return;
        }
        if (slot == CANCEL_SLOT) {
            event.setCancelled(true);
            player.closeInventory();
            KitEditing.end(player, true);
            editorKit.remove(player.getUniqueId());
            Msg.send(player, "§eKit editing cancelled.");
            plugin.lobby().giveLobbyItems(player, true);
            return;
        }
        if (slot == SAVE_SLOT) {
            event.setCancelled(true);
            saveEditor(player, kit, event);
            return;
        }
        if (slot == TRIM_SLOT || slot == SHIELD_SLOT) {
            event.setCancelled(true);
            if (!plugin.vip().canUseCosmetics(player)) {
                Msg.send(player, "§cBuy VIP to use this feature");
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && KitEditing.isEditing(player)) {
                    openTrimGui(player, kit);
                }
            });
            return;
        }
        if (slot == RESET_SLOT) {
            event.setCancelled(true);
            player.closeInventory();
            plugin.playerKits().reset(player.getUniqueId(), kit.name());
            pendingTrims.remove(player.getUniqueId());
            pendingShield.remove(player.getUniqueId());
            editorKit.remove(player.getUniqueId());
            KitEditing.end(player, true);
            Msg.send(player, "§aYour §e" + kit.display() + "§a layout was reset to the default.");
            plugin.lobby().giveLobbyItems(player, true);
            return;
        }
        if (slot >= CONTENT_SLOTS && slot < ARMOR_HELMET) {
            event.setCancelled(true);
            return;
        }
        if (slot >= ARMOR_HELMET && slot <= ARMOR_BOOTS) {
            event.setCancelled(true);
        }
    }

    private void refreshTrimLore(org.bukkit.inventory.Inventory inv, int[] trims) {
        for (int i = 0; i < 4; i++) {
            ItemStack piece = inv.getItem(ARMOR_HELMET + i);
            if (piece != null) {
                int p = trims[i * 2];
                int m = trims[i * 2 + 1];
                if (p >= 0 && m >= 0 && p < Cosmetics.PATTERNS.size()
                        && m < Cosmetics.MATERIALS.size()) {
                    Cosmetics.applyTrim(piece, Cosmetics.PATTERNS.get(p).pattern(),
                            Cosmetics.MATERIALS.get(m).material());
                }
                applyTrimLore(piece, i, trims);
            }
        }
    }

    private void applyTrimLore(ItemStack piece, int pieceIndex, int[] trims) {
        ItemMeta meta = piece.getItemMeta();
        if (meta == null) {
            return;
        }
        int p = trims[pieceIndex * 2];
        int m = trims[pieceIndex * 2 + 1];
        String pattern = p >= 0 && p < Cosmetics.PATTERNS.size()
                ? Cosmetics.PATTERNS.get(p).name() : "None";
        String material = m >= 0 && m < Cosmetics.MATERIALS.size()
                ? Cosmetics.MATERIALS.get(m).name() : "None";
        meta.setLore(List.of("§dTrim: §e" + pattern, "§dMaterial: §e" + material,
                "§7Left-click: pattern, right-click: material"));
        piece.setItemMeta(meta);
    }

    @EventHandler
    public void onEditorClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Menu menu) || !menu.isEditable()) {
            return;
        }
        if (event.getWhoClicked() instanceof Player p && event.getSlot() >= CONTENT_SLOTS) {
            plugin.getLogger().info("[debug] editor click slot=" + event.getSlot()
                    + " click=" + event.getClick() + " who=" + p.getName()
                    + " editing=" + KitEditing.isEditing(p));
        }
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getInventory()
                || event.getCurrentItem() == null
                || !KitEditing.isEditing(player)) {
            return;
        }
        Kit kit = editorKit.get(player.getUniqueId());
        if (kit == null) {
            return;
        }
        handleEditorClick(player, kit, event);
    }

    private void openTrimGui(Player player, Kit kit) {
        player.closeInventory();
        Menu gui = new Menu(6, TRIM_TITLE);
        int[] trims = pendingTrims.get(player.getUniqueId());
        if (trims == null) {
            trims = PlayerKits.emptyTrims();
            pendingTrims.put(player.getUniqueId(), trims);
        }
        pendingShield.putIfAbsent(player.getUniqueId(),
                plugin.playerKits().shieldIndex(player.getUniqueId(), kit.name()));
        gui.fill(Items.build(FILLER, " ", null, null, null));
        gui.item(38, shieldPreview(player));
        gui.item(40, shieldButton(player));
        gui.item(49, Items.build(Material.LIME_DYE, "§a§lDone",
                List.of("§7Return to the kit editor"), null, null));
        org.bukkit.inventory.Inventory inv = gui.getInventory();
        for (int i = 0; i < 4; i++) {
            refreshTrimRow(inv, kit, i, trims);
        }
        gui.open(player);
        plugin.getLogger().info("[debug] trim menu opened for " + player.getName());
    }

    @EventHandler
    public void onTrimGuiClick(InventoryClickEvent event) {
        String viewTitle = event.getView().getTitle();
        if (!TRIM_TITLE.equals(viewTitle)) {
            if (event.getWhoClicked() instanceof Player p && viewTitle.contains("Trims")) {
                plugin.getLogger().info("[debug] trim-title mismatch: '" + viewTitle + "'");
            }
            return;
        }
        event.setCancelled(true);
        plugin.getLogger().info("[debug] trim click slot=" + event.getSlot()
                + " click=" + event.getClick());
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getInventory()
                || event.getCurrentItem() == null
                || !KitEditing.isEditing(player)) {
            return;
        }
        Kit kit = editorKit.get(player.getUniqueId());
        if (kit != null) {
            handleTrimClick(player, kit, event);
        }
    }

    private void handleTrimClick(Player player, Kit kit, InventoryClickEvent event) {
        int slot = event.getSlot();
        org.bukkit.inventory.Inventory inv = event.getInventory();
        int[] trims = pendingTrims.get(player.getUniqueId());
        if (trims == null) {
            return;
        }
        boolean next = event.getClick().isLeftClick();
        for (int piece = 0; piece < 4; piece++) {
            int row = piece * 9;
            if (slot == row + 3) {
                trims[piece * 2] = cycle(trims[piece * 2], Cosmetics.PATTERNS.size(), next);
                refreshTrimRow(inv, kit, piece, trims);
                player.updateInventory();
                plugin.getLogger().info("[debug] pattern piece=" + piece + " -> " + trims[piece * 2]);
                return;
            }
            if (slot == row + 5) {
                trims[piece * 2 + 1] = cycle(trims[piece * 2 + 1], Cosmetics.MATERIALS.size(), next);
                refreshTrimRow(inv, kit, piece, trims);
                player.updateInventory();
                plugin.getLogger().info("[debug] material piece=" + piece + " -> " + trims[piece * 2 + 1]);
                return;
            }
        }
        if (slot == 40) {
            int current = pendingShield.getOrDefault(player.getUniqueId(), -1);
            pendingShield.put(player.getUniqueId(), cycle(current, Cosmetics.SHIELDS.size(), next));
            inv.setItem(38, shieldPreview(player));
            inv.setItem(40, shieldButton(player));
            player.updateInventory();
            return;
        }
        if (slot == 49) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && KitEditing.isEditing(player)) {
                    openEditor(player, kit);
                }
            });
        }
    }

    private void refreshTrimRow(org.bukkit.inventory.Inventory inv, Kit kit, int piece, int[] trims) {
        int row = piece * 9;
        ItemStack[] armor = kit.armor();
        String[] names = {"Helmet", "Chestplate", "Leggings", "Boots"};
        if (armor[piece] != null) {
            ItemStack pieceItem = armor[piece].clone();
            int p = trims[piece * 2];
            int m = trims[piece * 2 + 1];
            if (p >= 0 && m >= 0 && p < Cosmetics.PATTERNS.size()
                    && m < Cosmetics.MATERIALS.size()) {
                Cosmetics.applyTrim(pieceItem, Cosmetics.PATTERNS.get(p).pattern(),
                        Cosmetics.MATERIALS.get(m).material());
            }
            applyTrimLore(pieceItem, piece, trims);
            ItemMeta meta = pieceItem.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§f" + names[piece]);
                pieceItem.setItemMeta(meta);
            }
            inv.setItem(row + 1, pieceItem);
        }
        Cosmetics.TrimPatternChoice patternChoice =
                trims[piece * 2] >= 0 && trims[piece * 2] < Cosmetics.PATTERNS.size()
                        ? Cosmetics.PATTERNS.get(trims[piece * 2]) : null;
        inv.setItem(row + 3, trimItem("§d" + names[piece] + " Pattern", patternChoice));
        if (trims[piece * 2 + 1] >= 0 && trims[piece * 2 + 1] < Cosmetics.MATERIALS.size()) {
            inv.setItem(row + 5, materialItem(Cosmetics.MATERIALS.get(trims[piece * 2 + 1]),
                    Cosmetics.MATERIALS.get(trims[piece * 2 + 1]).name()));
        } else {
            inv.setItem(row + 5, materialItem(null, "None"));
        }
    }

    private int cycle(int current, int size, boolean next) {
        if (next) {
            return current + 1 >= size ? -1 : current + 1;
        }
        return current - 1 < -1 ? size - 1 : current - 1;
    }

    private ItemStack trimItem(String label, Cosmetics.TrimPatternChoice choice) {
        Material icon = choice != null ? patternTemplate(choice.name()) : Material.GRAY_DYE;
        String value = choice != null ? choice.name() : "None";
        return Items.build(icon, label + "§7: §e" + value,
                List.of("§eLeft-click: next, right-click: previous"), null, null);
    }

    private Material patternTemplate(String patternName) {
        try {
            return Material.valueOf(patternName.toUpperCase(java.util.Locale.ROOT)
                    + "_ARMOR_TRIM_SMITHING_TEMPLATE");
        } catch (IllegalArgumentException e) {
            return Material.PAPER;
        }
    }

    private ItemStack materialItem(Cosmetics.TrimMaterialChoice choice, String value) {
        Material icon = choice != null ? choice.icon() : Material.GRAY_DYE;
        return Items.build(icon, "§bMaterial §7: §e" + value,
                List.of("§eLeft-click: next, right-click: previous"), null, null);
    }

    private ItemStack shieldPreview(Player player) {
        int index = pendingShield.getOrDefault(player.getUniqueId(), -1);
        if (index < 0 || index >= Cosmetics.SHIELDS.size()) {
            return Items.build(Material.SHIELD, "§fShield",
                    List.of("§7Current design: §eNone"), null, null);
        }
        ItemStack shield = Cosmetics.shieldItem(Cosmetics.SHIELDS.get(index));
        ItemMeta meta = shield.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§fShield");
            meta.setLore(List.of("§7Current design: §e" + Cosmetics.SHIELDS.get(index).name()));
            shield.setItemMeta(meta);
        }
        return shield;
    }

    private void saveEditor(Player player, Kit kit, InventoryClickEvent event) {
        Map<Material, Integer> allowed = new HashMap<>();
        for (ItemStack it : kit.contents()) {
            addCount(allowed, it);
        }
        addCount(allowed, kit.offhand());
        ItemStack[] contents = new ItemStack[CONTENT_SLOTS];
        for (int i = 0; i < CONTENT_SLOTS; i++) {
            ItemStack it = event.getInventory().getItem(i);
            if (it == null || FILLER == it.getType()) {
                continue;
            }
            Integer left = allowed.get(it.getType());
            if (left == null || left <= 0) {
                continue;
            }
            allowed.put(it.getType(), left - 1);
            contents[i] = it.clone();
        }
        ItemStack[] kitArmor = kit.armor();
        ItemStack[] armor = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack it = event.getInventory().getItem(ARMOR_HELMET + i);
            if (it != null && FILLER != it.getType()
                    && kitArmor[i] != null && kitArmor[i].getType() == it.getType()) {
                ItemStack clean = it.clone();
                ItemMeta meta = clean.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName(null);
                    meta.setLore(null);
                    clean.setItemMeta(meta);
                }
                armor[i] = clean;
            }
        }
        int[] trims = pendingTrims.getOrDefault(player.getUniqueId(), PlayerKits.emptyTrims());
        int shield = pendingShield.getOrDefault(player.getUniqueId(), -1);
        plugin.getLogger().info("[debug] saved kit=" + kit.name() + " trims="
                + java.util.Arrays.toString(trims) + " shield=" + shield);
        plugin.playerKits().save(player.getUniqueId(), kit.name(), contents, trims, shield);
        pendingTrims.remove(player.getUniqueId());
        pendingShield.remove(player.getUniqueId());
        editorKit.remove(player.getUniqueId());
        event.setCursor(null);
        player.closeInventory();
        KitEditing.end(player, true);
        Msg.send(player, "§aYour §e" + kit.display() + "§a layout was saved!");
        plugin.lobby().giveLobbyItems(player, true);
    }

    private ItemStack lockedButton(String feature) {
        return Items.build(Material.BARRIER, "§c§l\uD83D\uDD12 " + feature + " (Locked)",
                List.of("§7Buy VIP to use this feature"), null, null);
    }

    private ItemStack shieldButton(Player player) {
        int index = pendingShield.getOrDefault(player.getUniqueId(), -1);
        if (index < 0 || index >= Cosmetics.SHIELDS.size()) {
            return Items.build(Material.GRAY_DYE, "§6§lShield Design: §7None",
                    List.of("§eLeft-click for next, right-click for previous"), null, null);
        }
        ItemStack shield = Cosmetics.shieldItem(Cosmetics.SHIELDS.get(index));
        org.bukkit.inventory.meta.ItemMeta meta = shield.getItemMeta();
        meta.setDisplayName("§6§lShield Design: §e" + Cosmetics.SHIELDS.get(index).name());
        meta.setLore(List.of("§eLeft-click for next, right-click for previous"));
        shield.setItemMeta(meta);
        return shield;
    }

    private static void addCount(Map<Material, Integer> counts, ItemStack item) {
        if (item != null && !item.getType().isAir()) {
            counts.merge(item.getType(), item.getAmount(), Integer::sum);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        boolean editorClosed = event.getInventory().getHolder() instanceof Menu menu
                && (menu.isEditable() || TRIM_TITLE.equals(event.getView().getTitle()));
        if (!editorClosed || !KitEditing.isEditing(player)) {
            return;
        }
        // Wait a tick: switching between the editor and trim menu also fires a close.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && KitEditing.isEditing(player)
                    && !(player.getOpenInventory().getTopInventory().getHolder() instanceof Menu)) {
                KitEditing.end(player, true);
                pendingTrims.remove(player.getUniqueId());
                pendingShield.remove(player.getUniqueId());
                editorKit.remove(player.getUniqueId());
                plugin.lobby().giveLobbyItems(player, true);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pendingTrims.remove(event.getPlayer().getUniqueId());
        pendingShield.remove(event.getPlayer().getUniqueId());
        editorKit.remove(event.getPlayer().getUniqueId());
        if (KitEditing.isEditing(event.getPlayer())) {
            KitEditing.end(event.getPlayer(), false);
        }
    }
}
