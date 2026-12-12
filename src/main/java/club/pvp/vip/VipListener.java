package club.pvp.vip;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.kit.KitEditing;
import club.pvp.util.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public final class VipListener implements Listener {

    private final ZenoPvPPlugin plugin;

    public VipListener(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::enforceLobbyElytra, 20L, 20L);
    }

    public void applyLobbyCosmetics(Player player) {
        if (plugin.ranks().rank(player.getUniqueId()) != Rank.VIP) {
            player.getInventory().setItem(3, null);
            player.getInventory().setItem(6, null);
            return;
        }
        player.getInventory().setItem(3, null);
        player.getInventory().setItem(6, windCharge());
        giveElytra(player);
        player.updateInventory();
    }

    private void enforceLobbyElytra() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (plugin.matches().get(player.getUniqueId()) != null
                    || KitEditing.isEditing(player)
                    || !plugin.lobby().isLobbySet()
                    || !plugin.lobby().isLobbyWorld(player.getWorld())) {
                continue;
            }
            if (plugin.ranks().rank(player.getUniqueId()) != Rank.VIP) {
                continue;
            }
            ItemStack chest = player.getInventory().getChestplate();
            if (chest == null || chest.getType() != Material.ELYTRA || !chest.getItemMeta().isUnbreakable()) {
                giveElytra(player);
            }
        }
    }

    private void giveElytra(Player player) {
        ItemStack elytra = new ItemStack(Material.ELYTRA);
        ItemMeta meta = elytra.getItemMeta();
        meta.setUnbreakable(true);
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE);
        elytra.setItemMeta(meta);
        player.getInventory().setChestplate(elytra);
    }

    @EventHandler
    public void onWindChargeLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof WindCharge)
                || !(event.getEntity().getShooter() instanceof Player player)) {
            return;
        }
        if (plugin.ranks().rank(player.getUniqueId()) != Rank.VIP
                || !plugin.lobby().isLobbySet()
                || !plugin.lobby().isLobbyWorld(player.getWorld())) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()
                    && plugin.lobby().isLobbyWorld(player.getWorld())
                    && plugin.matches().get(player.getUniqueId()) == null) {
                ItemStack slot = player.getInventory().getItem(6);
                if (slot == null || slot.getType() != Material.WIND_CHARGE) {
                    player.getInventory().setItem(6, windCharge());
                    player.updateInventory();
                }
            }
        }, 2L);
    }

    public boolean canUseCosmetics(Player player) {
        return plugin.ranks().rank(player.getUniqueId()) == Rank.VIP
                || player.isOp() || player.hasPermission("zenopvp.admin");
    }

    public void applyMatchCosmetics(Player player, Kit kit) {
        if (!canUseCosmetics(player)) {
            return;
        }
        ItemStack[] armor = player.getInventory().getArmorContents();
        boolean changed = false;
        int globalPattern = plugin.cosmetics().trimPattern(player.getUniqueId());
        int globalMaterial = plugin.cosmetics().trimMaterial(player.getUniqueId());
        if (globalPattern >= 0 && globalMaterial >= 0
                && globalPattern < Cosmetics.PATTERNS.size()
                && globalMaterial < Cosmetics.MATERIALS.size()) {
            for (int slot = 0; slot < armor.length; slot++) {
                if (armor[slot] == null) {
                    continue;
                }
                Cosmetics.applyTrim(armor[slot], Cosmetics.PATTERNS.get(globalPattern).pattern(),
                        Cosmetics.MATERIALS.get(globalMaterial).material());
                changed = true;
            }
        } else {
            int[] trims = plugin.playerKits().trims(player.getUniqueId(), kit.name());
            for (int i = 0; i < 4; i++) {
                int patternIndex = trims[i * 2];
                int materialIndex = trims[i * 2 + 1];
                int slot = 3 - i;
                if (patternIndex < 0 || materialIndex < 0
                        || patternIndex >= Cosmetics.PATTERNS.size()
                        || materialIndex >= Cosmetics.MATERIALS.size()
                        || slot >= armor.length || armor[slot] == null) {
                    continue;
                }
                Cosmetics.applyTrim(armor[slot], Cosmetics.PATTERNS.get(patternIndex).pattern(),
                        Cosmetics.MATERIALS.get(materialIndex).material());
                changed = true;
            }
        }
        if (changed) {
            player.getInventory().setArmorContents(armor);
        }
        int shieldIndex = plugin.cosmetics().shield(player.getUniqueId());
        if (shieldIndex < 0) {
            shieldIndex = plugin.playerKits().shieldIndex(player.getUniqueId(), kit.name());
        }
        if (shieldIndex >= 0 && shieldIndex < plugin.cosmetics().designs().size()) {
            Cosmetics.ShieldDesign design = plugin.cosmetics().designs().get(shieldIndex);
            ItemStack[] contents = player.getInventory().getContents();
            boolean shieldChanged = false;
            for (int i = 0; i < contents.length; i++) {
                ItemStack item = contents[i];
                if (item != null && item.getType() == Material.SHIELD) {
                    ItemStack designed = Cosmetics.shieldItem(design);
                    designed.addUnsafeEnchantments(item.getEnchantments());
                    contents[i] = designed;
                    shieldChanged = true;
                }
            }
            if (shieldChanged) {
                player.getInventory().setContents(contents);
            }
        }
    }

    public ItemStack windCharge() {
        return Items.build(Material.WIND_CHARGE, "§b§lWind Charge",
                List.of("§7Throw it to launch yourself", "§7and friends around the lobby",
                        "§7Never runs out!"),
                "windcharge", ZenoPvPPlugin.ITEM_KEY);
    }
}
