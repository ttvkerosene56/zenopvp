package club.pvp.kit;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class KitEditing {

    private static final Map<UUID, String> EDITING = new HashMap<>();
    private static final Map<UUID, ItemStack[]> STASH = new HashMap<>();

    private KitEditing() {
    }

    public static boolean isEditing(Player player) {
        return EDITING.containsKey(player.getUniqueId());
    }

    public static String editingKit(Player player) {
        return EDITING.get(player.getUniqueId());
    }

    public static ItemStack[] stash(Player player) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        ItemStack[] contents = player.getInventory().getContents();
        STASH.put(player.getUniqueId(), new ItemStack[][]{contents, armor}[0]);
        ItemStack[] armorCopy = new ItemStack[armor.length];
        System.arraycopy(armor, 0, armorCopy, 0, armor.length);
        STASH.put(player.getUniqueId(), concat(contents, armorCopy));
        return STASH.get(player.getUniqueId());
    }

    public static void restore(Player player) {
        ItemStack[] saved = STASH.remove(player.getUniqueId());
        EDITING.remove(player.getUniqueId());
        if (saved == null) {
            player.getInventory().clear();
            return;
        }
        ItemStack[] contents = new ItemStack[36];
        System.arraycopy(saved, 0, contents, 0, Math.min(36, saved.length));
        ItemStack[] armor = new ItemStack[4];
        int extra = saved.length - 36;
        if (extra > 0) {
            System.arraycopy(saved, 36, armor, 0, Math.min(4, extra));
        }
        player.getInventory().setContents(contents);
        player.getInventory().setArmorContents(armor);
        player.updateInventory();
    }

    public static void begin(Player player, String kitName) {
        stash(player);
        EDITING.put(player.getUniqueId(), kitName);
        player.setWalkSpeed(0f);
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                PotionEffect.INFINITE_DURATION, 0, false, false, false));
    }

    public static void end(Player player, boolean clearInventory) {
        EDITING.remove(player.getUniqueId());
        STASH.remove(player.getUniqueId());
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        player.setWalkSpeed(0.2f);
        if (clearInventory) {
            player.getInventory().clear();
        }
    }

    private static ItemStack[] concat(ItemStack[] a, ItemStack[] b) {
        ItemStack[] out = new ItemStack[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }
}
