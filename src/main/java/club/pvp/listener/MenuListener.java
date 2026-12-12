package club.pvp.listener;

import club.pvp.menu.Menu;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public final class MenuListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof Menu menu) {
            if (!menu.isEditable()) {
                event.setCancelled(true);
            } else if (event.getClickedInventory() != event.getInventory()
                    || (!event.getClick().isLeftClick() && !event.getClick().isRightClick())) {
                event.setCancelled(true);
            }
            if (event.getClickedInventory() == event.getInventory() && event.getCurrentItem() != null) {
                menu.handleClick(event);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }
}
