package club.pvp.menu;

import org.bukkit.Bukkit;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

public final class Menu implements InventoryHolder {

    private final Inventory inventory;
    private final boolean editable;
    private Consumer<InventoryClickEvent> click;

    public Menu(int rows, String title) {
        this(rows, title, false);
    }

    public Menu(int rows, String title, boolean editable) {
        rows = Math.max(1, Math.min(6, rows));
        this.editable = editable;
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    public Menu(InventoryType type, String title) {
        this.editable = false;
        this.inventory = Bukkit.createInventory(this, type, title);
    }

    public boolean isEditable() {
        return editable;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void onClick(Consumer<InventoryClickEvent> handler) {
        this.click = handler;
    }

    public void handleClick(InventoryClickEvent event) {
        if (click != null) {
            click.accept(event);
        }
    }

    public void item(int slot, ItemStack item) {
        inventory.setItem(slot, item);
    }

    public void fill(ItemStack item) {
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, item);
            }
        }
    }

    public void open(HumanEntity player) {
        player.openInventory(inventory);
    }
}
