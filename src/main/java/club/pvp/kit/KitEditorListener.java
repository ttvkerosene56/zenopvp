package club.pvp.kit;

import club.pvp.ZenoPvPPlugin;
import club.pvp.menu.KitLayout;
import club.pvp.menu.Menu;
import club.pvp.queue.QueueManager;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import club.pvp.vip.Cosmetics;
import club.pvp.vip.Rank;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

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
    private static final Material FILLER = Material.GRAY_STAINED_GLASS_PANE;

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Integer> pendingTrim = new HashMap<>();
    private final Map<UUID, Integer> pendingShield = new HashMap<>();
    private final Map<UUID, Boolean> editorCartHigh = new HashMap<>();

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
            used.add(33);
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
                if (name.equalsIgnoreCase("sub:ogv")) {
                    continue;
                }
                placeSelect(bySlot, used, placed, menu, plugin.kits().get(name), editLore);
            }
            for (Kit kit : plugin.kits().kits().values()) {
                if (!kit.isSubtier()
                        || kit.name().toLowerCase(java.util.Locale.ROOT).startsWith("sub:cart")
                        || kit.name().equalsIgnoreCase("sub:ogv")
                        || kit.display().toLowerCase(java.util.Locale.ROOT).contains("crystal")) {
                    continue;
                }
                placeSelect(bySlot, used, placed, menu, kit, editLore);
            }
            Kit ogv = plugin.kits().get("sub:ogv");
            if (ogv != null) {
                placed.add(displayKey(ogv));
                bySlot.put(33, ogv);
                menu.item(33, selectIcon(ogv, editLore));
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
        KitEditing.begin(player, kit.name());
        giveCatalog(player);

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
        boolean vip = plugin.ranks().rank(player.getUniqueId()) == Rank.VIP;
        pendingTrim.put(player.getUniqueId(), vip ? plugin.playerKits().trimIndex(player.getUniqueId(), kit.name()) : -1);
        pendingShield.put(player.getUniqueId(), vip ? plugin.playerKits().shieldIndex(player.getUniqueId(), kit.name()) : -1);
        editor.item(TRIM_SLOT, trimButton(player));
        editor.item(SHIELD_SLOT, shieldButton(player));
        editor.item(RESET_SLOT, Items.build(Material.RED_WOOL, "§c§lReset to Default",
                List.of("§7Go back to the default kit layout"), "editor_reset", ZenoPvPPlugin.ITEM_KEY));

        editor.onClick((event) -> handleEditorClick(player, kit, event));
        editor.open(player);
        Msg.send(player, "§7Editing §e" + kit.name() + "§7. Drag items from the bottom rows into the layout, "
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
            KitEditing.restore(player);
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
            if (plugin.ranks().rank(player.getUniqueId()) != Rank.VIP) {
                Msg.send(player, "§cTrims and shield designs are for §6VIP§c only!");
                return;
            }
            boolean next = event.getClick().isLeftClick();
            int max = slot == TRIM_SLOT ? Cosmetics.TRIMS.size() : Cosmetics.SHIELDS.size();
            Map<UUID, Integer> pending = slot == TRIM_SLOT ? pendingTrim : pendingShield;
            int current = pending.getOrDefault(player.getUniqueId(), -1);
            current = next ? current + 1 : current - 1;
            if (current < -1) {
                current = max - 1;
            }
            if (current >= max) {
                current = -1;
            }
            pending.put(player.getUniqueId(), current);
            event.getInventory().setItem(slot, slot == TRIM_SLOT ? trimButton(player) : shieldButton(player));
            return;
        }
        if (slot == RESET_SLOT) {
            event.setCancelled(true);
            player.closeInventory();
            plugin.playerKits().reset(player.getUniqueId(), kit.name());
            pendingTrim.remove(player.getUniqueId());
            pendingShield.remove(player.getUniqueId());
            KitEditing.restore(player);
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

    private void saveEditor(Player player, Kit kit, InventoryClickEvent event) {
        ItemStack[] contents = new ItemStack[CONTENT_SLOTS];
        for (int i = 0; i < CONTENT_SLOTS; i++) {
            ItemStack it = event.getInventory().getItem(i);
            contents[i] = it == null || FILLER == it.getType() ? null : it.clone();
        }
        ItemStack[] armor = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            ItemStack it = event.getInventory().getItem(ARMOR_HELMET + i);
            armor[i] = it == null || FILLER == it.getType() ? null : it.clone();
        }
        int trim = pendingTrim.getOrDefault(player.getUniqueId(), -1);
        int shield = pendingShield.getOrDefault(player.getUniqueId(), -1);
        plugin.playerKits().save(player.getUniqueId(), kit.name(), contents, trim, shield);
        pendingTrim.remove(player.getUniqueId());
        pendingShield.remove(player.getUniqueId());
        event.setCursor(null);
        player.closeInventory();
        KitEditing.restore(player);
        Msg.send(player, "§aYour §e" + kit.display() + "§a layout was saved!");
        plugin.lobby().giveLobbyItems(player, true);
    }

    private ItemStack trimButton(Player player) {
        int index = pendingTrim.getOrDefault(player.getUniqueId(), -1);
        if (index < 0 || index >= Cosmetics.TRIMS.size()) {
            return Items.build(Material.GRAY_DYE, "§d§lArmor Trim: §7None",
                    List.of("§eLeft-click for next, right-click for previous"), null, null);
        }
        Cosmetics.TrimPreset preset = Cosmetics.TRIMS.get(index);
        return Items.build(preset.icon(), "§d§lArmor Trim: §e" + preset.name(),
                List.of("§7Pattern: §e" + preset.pattern().getKey().getKey(),
                        "§7Material: §e" + preset.material().getKey().getKey(),
                        "§eLeft-click for next, right-click for previous"), null, null);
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

    private boolean matchesPiece(Material material, int slot) {
        String name = material.name();
        return switch (slot) {
            case ARMOR_HELMET -> name.endsWith("_HELMET");
            case ARMOR_CHEST -> name.endsWith("_CHESTPLATE");
            case ARMOR_LEGS -> name.endsWith("_LEGGINGS");
            case ARMOR_BOOTS -> name.endsWith("_BOOTS");
            default -> false;
        };
    }

    private void giveCatalog(Player player) {
        player.getInventory().clear();
        int slot = 0;
        slot = catalog(player, slot, item(Material.DIAMOND_SWORD, 1, Enchantment.SHARPNESS, 1));
        slot = catalog(player, slot, item(Material.NETHERITE_SWORD, 1, null, 0));
        slot = catalog(player, slot, item(Material.IRON_SWORD, 1, null, 0));
        slot = catalog(player, slot, item(Material.STONE_SWORD, 1, null, 0));
        slot = catalog(player, slot, item(Material.DIAMOND_AXE, 1, Enchantment.SHARPNESS, 1));
        slot = catalog(player, slot, item(Material.BOW, 1, Enchantment.POWER, 1));
        slot = catalog(player, slot, item(Material.CROSSBOW, 1, null, 0));
        slot = catalog(player, slot, item(Material.SHIELD, 1, null, 0));
        slot = catalog(player, slot, item(Material.FISHING_ROD, 1, null, 0));
        slot = catalog(player, slot, item(Material.ENDER_PEARL, 16, null, 0));
        slot = catalog(player, slot, item(Material.GOLDEN_APPLE, 8, null, 0));
        slot = catalog(player, slot, item(Material.COOKED_BEEF, 64, null, 0));
        slot = catalog(player, slot, item(Material.OBSIDIAN, 64, null, 0));
        slot = catalog(player, slot, item(Material.END_CRYSTAL, 64, null, 0));
        slot = catalog(player, slot, item(Material.TOTEM_OF_UNDYING, 8, null, 0));
        slot = catalog(player, slot, item(Material.RESPAWN_ANCHOR, 16, null, 0));
        slot = catalog(player, slot, item(Material.GLOWSTONE, 64, null, 0));
        slot = catalog(player, slot, item(Material.COBBLESTONE, 64, null, 0));
        slot = catalog(player, slot, item(Material.COBBLESTONE, 64, null, 0));
        slot = catalog(player, slot, item(Material.COBBLESTONE, 64, null, 0));
        slot = catalog(player, slot, item(Material.COBBLESTONE, 64, null, 0));
        slot = catalog(player, slot, item(Material.ARROW, 64, null, 0));
        slot = catalog(player, slot, item(Material.WATER_BUCKET, 1, null, 0));
        slot = catalog(player, slot, item(Material.LAVA_BUCKET, 1, null, 0));
        slot = catalog(player, slot, item(Material.DIAMOND_HELMET, 1, Enchantment.PROTECTION, 2));
        slot = catalog(player, slot, item(Material.DIAMOND_CHESTPLATE, 1, Enchantment.PROTECTION, 2));
        slot = catalog(player, slot, item(Material.DIAMOND_LEGGINGS, 1, Enchantment.PROTECTION, 2));
        slot = catalog(player, slot, item(Material.DIAMOND_BOOTS, 1, Enchantment.PROTECTION, 2));
        slot = catalog(player, slot, item(Material.NETHERITE_HELMET, 1, Enchantment.PROTECTION, 3));
        slot = catalog(player, slot, item(Material.NETHERITE_CHESTPLATE, 1, Enchantment.PROTECTION, 3));
        slot = catalog(player, slot, item(Material.NETHERITE_LEGGINGS, 1, Enchantment.PROTECTION, 3));
        slot = catalog(player, slot, item(Material.NETHERITE_BOOTS, 1, Enchantment.PROTECTION, 3));
        slot = catalog(player, slot, splash(PotionType.STRONG_HEALING, 8));
        slot = catalog(player, slot, splash(PotionType.STRONG_SWIFTNESS, 8));
        slot = catalog(player, slot, splash(PotionType.STRONG_STRENGTH, 8));
        slot = catalog(player, slot, splash(PotionType.FIRE_RESISTANCE, 8));
        player.updateInventory();
    }

    private int catalog(Player player, int slot, ItemStack item) {
        if (slot < 36) {
            player.getInventory().setItem(slot, item);
        }
        return slot + 1;
    }

    private ItemStack splash(PotionType type, int amount) {
        ItemStack potion = new ItemStack(Material.SPLASH_POTION, amount);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.setBasePotionType(type);
        potion.setItemMeta(meta);
        return potion;
    }

    private static ItemStack item(Material m, int amount, Enchantment ench, int level) {
        ItemStack it = new ItemStack(m, amount);
        if (ench != null) {
            it.addUnsafeEnchantment(ench, level);
        }
        return it;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof Menu menu && menu.isEditable()
                && KitEditing.isEditing(player)) {
            KitEditing.restore(player);
            pendingTrim.remove(player.getUniqueId());
            pendingShield.remove(player.getUniqueId());
            plugin.lobby().giveLobbyItems(player, true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pendingTrim.remove(event.getPlayer().getUniqueId());
        pendingShield.remove(event.getPlayer().getUniqueId());
        if (KitEditing.isEditing(event.getPlayer())) {
            KitEditing.restore(event.getPlayer());
        }
    }
}
