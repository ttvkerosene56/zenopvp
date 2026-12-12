package club.pvp.party;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.menu.KitLayout;
import club.pvp.menu.Menu;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PartyListener {

    private static final int[] BLUE_SLOTS = {1, 2, 3, 10, 11, 12, 19, 20, 21, 28, 29, 30, 37, 38, 39, 46, 47, 48};
    private static final int[] RED_SLOTS = {5, 6, 7, 14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43, 50, 51, 52};
    private static final int[] FFA_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 23, 24, 25};

    private final ZenoPvPPlugin plugin;

    public PartyListener(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public void openMenu(Player player) {
        Party party = plugin.parties().partyOf(player.getUniqueId());
        if (party == null) {
            openCreateMenu(player);
        } else {
            openDecisionMenu(player, party);
        }
    }

    private void openCreateMenu(Player player) {
        Menu menu = new Menu(3, "§8Parties");
        menu.item(13, Items.build(Material.GOAT_HORN, "§6§lCreate a Party",
                List.of("§7Click to create your own party",
                        "§7Then invite players with §e/party invite <player>"), null, null));
        menu.onClick((event) -> {
            ItemStack item = event.getCurrentItem();
            if (item == null || item.getType() != Material.GOAT_HORN) {
                return;
            }
            player.closeInventory();
            if (plugin.parties().create(player)) {
                Msg.send(player, "§aParty created! Invite players with §e/party invite <player>§a.");
                plugin.lobby().refreshPartyItem(player);
                openMenu(player);
            } else {
                Msg.send(player, "§cYou already have a party.");
            }
        });
        menu.open(player);
    }

    private void openDecisionMenu(Player player, Party party) {
        Menu menu = new Menu(4, "§5★ Manage Party");
        boolean leader = party.isLeader(player.getUniqueId());

        menu.item(11, chestplate(Color.WHITE, "§f§lFFA",
                List.of("§7Every member fights alone", "§eClick to pick participants")));
        menu.item(15, chestplate(Color.fromRGB(0x1D5FD1), "§9§lSplit",
                List.of("§7Blue team against red team", "§eClick to set up teams")));

        menu.item(27, Items.build(Material.ENDER_PEARL, leader ? "§c§lDisband Party" : "§c§lLeave Party",
                List.of(leader ? "§7Click to disband" : "§7Click to leave"), null, null));

        ItemStack members = head(player.getUniqueId(), party, player, null);
        ItemMeta membersMeta = members.getItemMeta();
        membersMeta.setDisplayName("§d§lMembers §7(" + party.size() + ")");
        List<String> names = new ArrayList<>();
        for (String name : party.memberNames()) {
            names.add("§7• §f" + name);
        }
        membersMeta.setLore(names);
        members.setItemMeta(membersMeta);
        menu.item(31, members);

        menu.item(35, Items.build(Material.SPYGLASS, "§e§lInvite Players",
                List.of("§7Click for the invite command"), null, null));

        menu.onClick((event) -> {
            int clicked = event.getSlot();
            if (clicked == 11 || clicked == 15) {
                if (!party.isLeader(player.getUniqueId())) {
                    Msg.send(player, "§cOnly the party leader can set up games.");
                    return;
                }
                if (clicked == 11) {
                    party.setupFfa();
                    openFfaMenu(player, party);
                } else {
                    party.setupSplit();
                    openSplitMenu(player, party);
                }
            } else if (clicked == 27) {
                player.closeInventory();
                if (party.isLeader(player.getUniqueId())) {
                    plugin.parties().disband(party);
                } else {
                    plugin.parties().leave(player);
                }
            } else if (clicked == 35) {
                player.closeInventory();
                Msg.send(player, "§7Invite players with §e/party invite <player>");
            }
        });
        menu.fill(Items.build(Material.GRAY_STAINED_GLASS_PANE, " ", null, null, null));
        menu.open(player);
    }

    private ItemStack chestplate(Color color, String name, List<String> lore) {
        ItemStack item = Items.build(Material.LEATHER_CHESTPLATE, name, lore, null, null);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return KitLayout.clean(item);
    }

    private void openSplitMenu(Player player, Party party) {
        Menu menu = new Menu(6, "§8Split Teams");
        menu.item(0, Items.build(Material.GOAT_HORN, "§eBack to Party Setup",
                List.of("§7Click to go back"), null, null));
        menu.item(8, Items.build(Material.EMERALD, "§a§lStart Split Match",
                List.of("§7Starts the match with the current teams",
                        "§7You will pick a kit next"), null, null));
        for (int s : new int[]{4, 13, 22, 31, 40, 49}) {
            menu.item(s, Items.build(Material.GRAY_STAINED_GLASS_PANE, "§7", null, null, null));
        }
        for (int s : new int[]{9, 18, 27, 36, 45}) {
            menu.item(s, Items.build(Material.BLUE_STAINED_GLASS_PANE, "§9§lBlue Team", null, null, null));
        }
        for (int s : new int[]{17, 26, 35, 44, 53}) {
            menu.item(s, Items.build(Material.RED_STAINED_GLASS_PANE, "§c§lRed Team", null, null, null));
        }
        Map<Integer, UUID> bySlot = new HashMap<>();
        int b = 0;
        for (UUID id : party.blueTeam()) {
            if (b >= BLUE_SLOTS.length) {
                break;
            }
            bySlot.put(BLUE_SLOTS[b], id);
            menu.item(BLUE_SLOTS[b++], head(id, party, player, "§eClick to move to Red Team"));
        }
        int r = 0;
        for (UUID id : party.redTeam()) {
            if (r >= RED_SLOTS.length) {
                break;
            }
            bySlot.put(RED_SLOTS[r], id);
            menu.item(RED_SLOTS[r++], head(id, party, player, "§eClick to move to Blue Team"));
        }
        menu.onClick((event) -> {
            int clicked = event.getSlot();
            ItemStack item = event.getCurrentItem();
            if (item == null) {
                return;
            }
            if (item.getType() == Material.GOAT_HORN) {
                openDecisionMenu(player, party);
                return;
            }
            if (item.getType() == Material.EMERALD) {
                if (!party.isLeader(player.getUniqueId())) {
                    Msg.send(player, "§cOnly the party leader can start the match.");
                    return;
                }
                openKitMenu(player, party, true);
                return;
            }
            UUID id = bySlot.get(clicked);
            if (id == null || item.getType() != Material.PLAYER_HEAD) {
                return;
            }
            if (!party.isLeader(player.getUniqueId()) && !id.equals(player.getUniqueId())) {
                Msg.send(player, "§cYou can only move your own head.");
                return;
            }
            party.moveToOtherTeam(id);
            openSplitMenu(player, party);
        });
        menu.open(player);
    }

    private void openFfaMenu(Player player, Party party) {
        Menu menu = new Menu(3, "§8FFA Participants");
        menu.item(0, Items.build(Material.GOAT_HORN, "§eBack to Party Setup",
                List.of("§7Click to go back"), null, null));
        menu.item(22, Items.build(Material.EMERALD, "§a§lStart FFA Match",
                List.of("§7Starts the match with the selected players",
                        "§7You will pick a kit next"), null, null));
        Map<Integer, UUID> bySlot = new HashMap<>();
        int i = 0;
        for (UUID id : party.members()) {
            if (i >= FFA_SLOTS.length) {
                break;
            }
            bySlot.put(FFA_SLOTS[i], id);
            boolean in = party.participating(id);
            ItemStack head = head(id, party, player, null);
            List<String> lore = new ArrayList<>();
            lore.add(in ? "§aParticipating" : "§7Sitting out");
            lore.add("§eClick to toggle");
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setLore(lore);
            if (in) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            head.setItemMeta(meta);
            menu.item(FFA_SLOTS[i++], head);
        }
        menu.onClick((event) -> {
            int clicked = event.getSlot();
            ItemStack item = event.getCurrentItem();
            if (item == null) {
                return;
            }
            if (item.getType() == Material.GOAT_HORN) {
                openDecisionMenu(player, party);
                return;
            }
            if (item.getType() == Material.EMERALD) {
                if (!party.isLeader(player.getUniqueId())) {
                    Msg.send(player, "§cOnly the party leader can start the match.");
                    return;
                }
                openKitMenu(player, party, false);
                return;
            }
            UUID id = bySlot.get(clicked);
            if (id == null || item.getType() != Material.PLAYER_HEAD) {
                return;
            }
            if (!party.isLeader(player.getUniqueId()) && !id.equals(player.getUniqueId())) {
                Msg.send(player, "§cYou can only toggle yourself.");
                return;
            }
            if (party.participating(id)) {
                party.ffaParticipants().remove(id);
            } else {
                party.ffaParticipants().add(id);
            }
            openFfaMenu(player, party);
        });
        menu.open(player);
    }

    private void openKitMenu(Player player, Party party, boolean split) {
        Menu menu = new Menu(6, "§8Select Gamemode Kit");
        Map<Integer, String> bySlot = new HashMap<>();
        int slot = 0;
        for (Kit kit : plugin.kits().kits().values()) {
            if (kit.name().startsWith("sub:") || slot >= menu.getInventory().getSize()) {
                continue;
            }
            ItemStack icon = plugin.kits().iconItem(kit);
            if (!plugin.arenas().hasTemplate(kit.arenaType())) {
                ItemMeta meta = icon.getItemMeta();
                meta.setDisplayName("§7§m" + kit.name());
                meta.setLore(List.of("§cTemporarily disabled"));
                icon.setItemMeta(meta);
            }
            bySlot.put(slot, kit.name());
            menu.item(slot++, icon);
        }
        menu.onClick((event) -> {
            String kitName = bySlot.get(event.getSlot());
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
            if (split) {
                startSplit(player, party, kit);
            } else {
                startFfa(player, party, kit);
            }
        });
        menu.open(player);
    }

    private void startSplit(Player player, Party party, Kit kit) {
        List<UUID> blue = new ArrayList<>();
        List<UUID> red = new ArrayList<>();
        for (UUID id : party.blueTeam()) {
            if (isOnline(id)) {
                blue.add(id);
            }
        }
        for (UUID id : party.redTeam()) {
            if (isOnline(id)) {
                red.add(id);
            }
        }
        if (blue.isEmpty() || red.isEmpty()) {
            Msg.send(player, "§cBoth teams need at least one online player.");
            return;
        }
        if (!plugin.matches().startMatch(blue, red, kit)) {
            Msg.send(player, "§cCould not start the match. Someone may already be in one, or no arena is free.");
            return;
        }
        party.resetSetup();
        player.closeInventory();
    }

    private void startFfa(Player player, Party party, Kit kit) {
        List<UUID> players = new ArrayList<>();
        for (UUID id : party.ffaParticipants()) {
            if (isOnline(id)) {
                players.add(id);
            }
        }
        if (players.size() < 2) {
            Msg.send(player, "§cFFA needs at least two participating players.");
            return;
        }
        if (!plugin.matches().startFfa(players, kit)) {
            Msg.send(player, "§cCould not start the match. Someone may already be in one, or no arena is free.");
            return;
        }
        party.resetSetup();
        player.closeInventory();
    }

    private boolean isOnline(UUID id) {
        Player p = Bukkit.getPlayer(id);
        return p != null && p.isOnline();
    }

    private ItemStack head(UUID id, Party party, Player viewer, String extraLore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        Player p = Bukkit.getPlayer(id);
        String name = p != null ? p.getName() : "?";
        meta.setDisplayName((id.equals(party.leader()) ? "§6★ " : "§7") + name);
        List<String> lore = new ArrayList<>();
        lore.add(id.equals(party.leader()) ? "§7Party Leader" : "§7Party Member");
        if (extraLore != null) {
            lore.add(extraLore);
        }
        meta.setLore(lore);
        if (p != null) {
            meta.setOwningPlayer(p);
        }
        head.setItemMeta(meta);
        return head;
    }
}
