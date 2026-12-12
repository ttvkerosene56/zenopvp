package club.pvp.menu;

import club.pvp.util.Items;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** Shared 5-row layout for the queue and kit select menus. */
public final class KitLayout {

    public static final int ROWS = 5;
    public static final int VANILLA_SLOT = 22;
    public static final int SPEAR_SLOT = 28;
    public static final int DISC_SLOT = 40;
    public static final List<Integer> EXTRA_SLOTS = List.of(29, 30, 31, 32, 33, 34);
    public static final List<Integer> SUBTIER_SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34);

    private KitLayout() {
    }

    /** Blue pane border and cyan middle row; only empty slots are touched. */
    public static void frame(Menu menu) {
        ItemStack blue = Items.build(Material.BLUE_STAINED_GLASS_PANE, " ", null, null, null);
        ItemStack cyan = Items.build(Material.CYAN_STAINED_GLASS_PANE, " ", null, null, null);
        for (int slot = 0; slot < ROWS * 9; slot++) {
            if (menu.getInventory().getItem(slot) != null) {
                continue;
            }
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == ROWS - 1 || col == 0 || col == 8) {
                menu.item(slot, blue);
            } else if (row == 2) {
                menu.item(slot, cyan);
            }
        }
    }

    /** Removes attribute, enchant and disc song lines from a menu icon. */
    public static ItemStack clean(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.setAttributeModifiers(item.getType().getDefaultAttributeModifiers());
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack pageDisc(int page) {
        String on = "\u00a7a\u25ba ";
        String off = "\u00a77\u2022 \u00a7f";
        return clean(Items.build(Material.MUSIC_DISC_FAR, "\u00a76\u272a Kit Pages",
                List.of((page == 0 ? on : off) + "Main Kits", (page == 1 ? on : off) + "Subtiers"), null, null));
    }
}
