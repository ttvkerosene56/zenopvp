package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.menu.Menu;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import club.pvp.vip.Cosmetics;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.entity.Player;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CosmeticsCommand implements CommandExecutor, Listener {

    private static final String TITLE = "§dCosmetics";
    private static final String DESIGNER_TITLE = "§cBanner Designer";
    private static final int PATTERN_SLOT = 10;
    private static final int MATERIAL_SLOT = 12;
    private static final int PREVIEW_SLOT = 14;
    private static final int BANNER_SLOT = 20;
    private static final int BANNER_PREVIEW = 22;
    private static final int DESIGNER_SLOT = 24;
    private static final int DONE_SLOT = 49;
    private static final int D_PREVIEW = 4;
    private static final int D_DESIGN = 10;
    private static final int D_TYPE = 12;
    private static final int D_COLOR = 14;
    private static final int D_ADD = 16;
    private static final int D_DELETE = 20;
    private static final int D_SAVE = 24;
    private static final int D_BACK = 49;

    private static final List<PatternType> TYPES = List.of(
            PatternType.BASE, PatternType.BORDER, PatternType.BRICKS, PatternType.CIRCLE,
            PatternType.CREEPER, PatternType.CROSS, PatternType.CURLY_BORDER,
            PatternType.DIAGONAL_LEFT, PatternType.DIAGONAL_RIGHT, PatternType.DIAGONAL_UP_LEFT,
            PatternType.DIAGONAL_UP_RIGHT, PatternType.FLOW, PatternType.FLOWER, PatternType.GLOBE,
            PatternType.GRADIENT, PatternType.GRADIENT_UP, PatternType.GUSTER,
            PatternType.HALF_HORIZONTAL, PatternType.HALF_HORIZONTAL_BOTTOM,
            PatternType.HALF_VERTICAL, PatternType.HALF_VERTICAL_RIGHT, PatternType.MOJANG,
            PatternType.PIGLIN, PatternType.RHOMBUS, PatternType.SKULL, PatternType.SMALL_STRIPES,
            PatternType.SQUARE_BOTTOM_LEFT, PatternType.SQUARE_BOTTOM_RIGHT,
            PatternType.SQUARE_TOP_LEFT, PatternType.SQUARE_TOP_RIGHT,
            PatternType.STRAIGHT_CROSS, PatternType.STRIPE_BOTTOM, PatternType.STRIPE_CENTER,
            PatternType.STRIPE_DOWNLEFT, PatternType.STRIPE_DOWNRIGHT, PatternType.STRIPE_LEFT,
            PatternType.STRIPE_MIDDLE, PatternType.STRIPE_RIGHT, PatternType.STRIPE_TOP,
            PatternType.TRIANGLE_BOTTOM, PatternType.TRIANGLE_TOP,
            PatternType.TRIANGLES_BOTTOM, PatternType.TRIANGLES_TOP);

    private static final List<DyeColor> COLORS = List.of(DyeColor.values());

    private static final class Designer {
        int designIndex;
        String name;
        DyeColor base;
        List<Pattern> patterns;
        int typeIndex = 0;
        int colorIndex = 0;
    }

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Designer> designers = new HashMap<>();

    public CosmeticsCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!plugin.vip().canUseCosmetics(player)) {
            Msg.send(player, "§cBuy VIP to use this feature");
            return true;
        }
        openGui(player);
        return true;
    }

    private void openGui(Player player) {
        Menu gui = new Menu(6, TITLE);
        gui.fill(Items.build(Material.GRAY_STAINED_GLASS_PANE, " ", null, null, null));
        refreshGui(gui.getInventory(), player);
        gui.open(player);
    }

    private void refreshGui(Inventory inv, Player player) {
        UUID id = player.getUniqueId();
        ItemStack[] contents = new ItemStack[54];
        ItemStack filler = Items.build(Material.GRAY_STAINED_GLASS_PANE, " ", null, null, null);
        Arrays.fill(contents, filler);
        contents[PATTERN_SLOT] = Items.build(Material.PAPER,
                "§dTrim Pattern: §e" + patternName(plugin.cosmetics().trimPattern(id)),
                List.of("§eLeft-click: next, right-click: previous"), null, null);
        contents[MATERIAL_SLOT] = Items.build(materialIcon(plugin.cosmetics().trimMaterial(id)),
                "§bTrim Material: §e" + materialName(plugin.cosmetics().trimMaterial(id)),
                List.of("§eLeft-click: next, right-click: previous"), null, null);
        ItemStack preview = new ItemStack(Material.DIAMOND_HELMET);
        int p = plugin.cosmetics().trimPattern(id);
        int m = plugin.cosmetics().trimMaterial(id);
        if (p >= 0 && m >= 0 && p < Cosmetics.PATTERNS.size() && m < Cosmetics.MATERIALS.size()) {
            Cosmetics.applyTrim(preview, Cosmetics.PATTERNS.get(p).pattern(),
                    Cosmetics.MATERIALS.get(m).material());
        }
        contents[PREVIEW_SLOT] = named(preview, "§fTrim Preview",
                List.of("§7Applied to every kit in matches"));
        int s = plugin.cosmetics().shield(id);
        String shieldName = s >= 0 && plugin.cosmetics().design(s) != null
                ? plugin.cosmetics().design(s).name() : "None";
        contents[BANNER_SLOT] = Items.build(Material.SHIELD, "§6Banner Design: §e" + shieldName,
                List.of("§eLeft-click: next, right-click: previous"), null, null);
        contents[BANNER_PREVIEW] = s >= 0 && plugin.cosmetics().design(s) != null
                ? named(Cosmetics.shieldItem(plugin.cosmetics().design(s)), "§f" + shieldName,
                        List.of("§7Applied to every kit in matches"))
                : Items.build(Material.SHIELD, "§fNo Banner",
                        List.of("§7Cycles through None first"), null, null);
        if (player.isOp() || player.hasPermission("zenopvp.admin")) {
            contents[DESIGNER_SLOT] = Items.build(Material.CRAFTING_TABLE, "§c§lBanner Designer",
                    List.of("§7Edit banner designs layer by layer"), null, null);
        }
        contents[DONE_SLOT] = Items.build(Material.LIME_DYE, "§a§lDone",
                List.of("§7Close the menu"), null, null);
        if (inv != null) {
            inv.setContents(contents);
        }
        player.updateInventory();
    }

    private void openDesigner(Player player, int designIndex) {
        Designer d = new Designer();
        d.designIndex = designIndex;
        loadDraft(d);
        designers.put(player.getUniqueId(), d);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.closeInventory();
            Menu gui = new Menu(6, DESIGNER_TITLE);
            gui.fill(Items.build(Material.GRAY_STAINED_GLASS_PANE, " ", null, null, null));
            refreshDesigner(gui.getInventory(), player);
            gui.open(player);
        });
    }

    private void loadDraft(Designer d) {
        Cosmetics.ShieldDesign design = plugin.cosmetics().design(d.designIndex);
        if (design == null) {
            d.designIndex = 0;
            design = plugin.cosmetics().design(0);
        }
        if (design == null) {
            d.name = "Custom 1";
            d.base = DyeColor.WHITE;
            d.patterns = new ArrayList<>();
            return;
        }
        d.name = design.name();
        d.base = design.base();
        d.patterns = new ArrayList<>(Arrays.asList(design.patterns()));
    }

    private void refreshDesigner(Inventory inv, Player player) {
        Designer d = designers.get(player.getUniqueId());
        if (d == null || inv == null) {
            return;
        }
        ItemStack[] contents = inv.getContents();
        ItemStack filler = Items.build(Material.GRAY_STAINED_GLASS_PANE, " ", null, null, null);
        Arrays.fill(contents, filler);
        contents[D_BACK] = Items.build(Material.BARRIER, "§c§lBack",
                List.of("§7Return to /cosmetics"), null, null);
        ItemStack preview = new ItemStack(Material.SHIELD);
        org.bukkit.block.banner.Pattern[] layers =
                d.patterns.toArray(new org.bukkit.block.banner.Pattern[0]);
        preview = applyLayers(preview, d.base, layers);
        contents[D_PREVIEW] = named(preview, "§f" + d.name,
                List.of("§7Base: §e" + d.base.name(), "§7Layers: §e" + d.patterns.size()));
        contents[D_DESIGN] = Items.build(Material.NAME_TAG, "§7Design: §e" + d.name,
                List.of("§eLeft-click: next design, right-click: previous"), null, null);
        contents[D_TYPE] = Items.build(Material.PAPER,
                "§dNew Pattern: §e" + TYPES.get(d.typeIndex).name(),
                List.of("§eLeft-click: next, right-click: previous"), null, null);
        contents[D_COLOR] = named(dyeItem(COLORS.get(d.colorIndex)),
                "§bPattern Color: §e" + COLORS.get(d.colorIndex).name(),
                List.of("§eLeft-click: next, right-click: previous"));
        contents[D_ADD] = Items.build(Material.LIME_DYE, "§a§lAdd Pattern",
                List.of("§7Adds the chosen pattern on top"), null, null);
        contents[D_DELETE] = Items.build(Material.RED_DYE, "§c§lDelete Last Pattern",
                List.of("§7Removes the top layer"), null, null);
        contents[D_SAVE] = Items.build(Material.WRITABLE_BOOK, "§a§lSave Design",
                List.of("§7Saves this design for the whole server"), null, null);
        inv.setContents(contents);
        player.updateInventory();
    }

    private ItemStack applyLayers(ItemStack shield, DyeColor base,
                                  org.bukkit.block.banner.Pattern[] patterns) {
        org.bukkit.inventory.meta.BlockStateMeta meta =
                (org.bukkit.inventory.meta.BlockStateMeta) shield.getItemMeta();
        org.bukkit.block.Banner banner = (org.bukkit.block.Banner) meta.getBlockState();
        banner.setBaseColor(base);
        for (org.bukkit.block.banner.Pattern pattern : patterns) {
            banner.addPattern(pattern);
        }
        meta.setBlockState(banner);
        shield.setItemMeta(meta);
        return shield;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();
        if (TITLE.equals(title)) {
            handleGuiClick(event);
        } else if (DESIGNER_TITLE.equals(title)) {
            handleDesignerClick(event);
        }
    }

    private void handleGuiClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getInventory()
                || event.getCurrentItem() == null) {
            return;
        }
        if (!plugin.vip().canUseCosmetics(player)) {
            return;
        }
        UUID id = player.getUniqueId();
        int slot = event.getSlot();
        boolean next = event.getClick().isLeftClick();
        if (slot == PATTERN_SLOT) {
            plugin.cosmetics().setTrimPattern(id,
                    cycle(plugin.cosmetics().trimPattern(id), Cosmetics.PATTERNS.size(), next));
            refreshGui(event.getInventory(), player);
        } else if (slot == MATERIAL_SLOT) {
            plugin.cosmetics().setTrimMaterial(id,
                    cycle(plugin.cosmetics().trimMaterial(id), Cosmetics.MATERIALS.size(), next));
            refreshGui(event.getInventory(), player);
        } else if (slot == BANNER_SLOT) {
            plugin.cosmetics().setShield(id,
                    cycle(plugin.cosmetics().shield(id), plugin.cosmetics().designs().size(), next));
            refreshGui(event.getInventory(), player);
        } else if (slot == DESIGNER_SLOT && event.getCurrentItem().getType() == Material.CRAFTING_TABLE) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    openDesigner(player, 0);
                }
            });
        } else if (slot == DONE_SLOT) {
            player.closeInventory();
        }
    }

    private void handleDesignerClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getInventory()
                || event.getCurrentItem() == null) {
            return;
        }
        if (!player.isOp() && !player.hasPermission("zenopvp.admin")) {
            return;
        }
        Designer d = designers.get(player.getUniqueId());
        if (d == null) {
            return;
        }
        int slot = event.getSlot();
        boolean next = event.getClick().isLeftClick();
        switch (slot) {
            case D_DESIGN -> {
                int size = plugin.cosmetics().designs().size();
                d.designIndex = next
                        ? (d.designIndex + 1) % size
                        : (d.designIndex - 1 + size) % size;
                loadDraft(d);
                refreshDesigner(event.getInventory(), player);
            }
            case D_TYPE -> {
                d.typeIndex = next
                        ? (d.typeIndex + 1) % TYPES.size()
                        : (d.typeIndex - 1 + TYPES.size()) % TYPES.size();
                refreshDesigner(event.getInventory(), player);
            }
            case D_COLOR -> {
                d.colorIndex = next
                        ? (d.colorIndex + 1) % COLORS.size()
                        : (d.colorIndex - 1 + COLORS.size()) % COLORS.size();
                refreshDesigner(event.getInventory(), player);
            }
            case D_ADD -> {
                d.patterns.add(new Pattern(COLORS.get(d.colorIndex), TYPES.get(d.typeIndex)));
                refreshDesigner(event.getInventory(), player);
            }
            case D_DELETE -> {
                if (!d.patterns.isEmpty()) {
                    d.patterns.remove(d.patterns.size() - 1);
                }
                refreshDesigner(event.getInventory(), player);
            }
            case D_SAVE -> {
                plugin.cosmetics().saveDesign(new Cosmetics.ShieldDesign(d.name, d.base,
                        d.patterns.toArray(new Pattern[0])));
                Msg.send(player, "§aBanner design §e" + d.name + "§a saved.");
                refreshDesigner(event.getInventory(), player);
            }
            case D_BACK -> Bukkit.getScheduler().runTask(plugin, () -> {
                designers.remove(player.getUniqueId());
                if (player.isOnline()) {
                    player.closeInventory();
                    openGui(player);
                }
            });
            default -> {
            }
        }
    }

    private int cycle(int current, int size, boolean next) {
        if (next) {
            return current + 1 >= size ? -1 : current + 1;
        }
        return current - 1 < -1 ? size - 1 : current - 1;
    }

    private String patternName(int index) {
        return index >= 0 && index < Cosmetics.PATTERNS.size()
                ? Cosmetics.PATTERNS.get(index).name() : "None";
    }

    private String materialName(int index) {
        return index >= 0 && index < Cosmetics.MATERIALS.size()
                ? Cosmetics.MATERIALS.get(index).name() : "None";
    }

    private Material materialIcon(int index) {
        return index >= 0 && index < Cosmetics.MATERIALS.size()
                ? Cosmetics.MATERIALS.get(index).icon() : Material.GRAY_DYE;
    }

    private ItemStack dyeItem(DyeColor color) {
        return new ItemStack(Material.valueOf(color.name() + "_DYE"));
    }

    private ItemStack named(ItemStack item, String name, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

}
