package club.pvp.lobby;

import club.pvp.ZenoPvPPlugin;
import club.pvp.party.Party;
import club.pvp.util.Items;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class LobbyManager {

    private static final String BACKUP_FILE = "lobbybackup.yml";
    private static final int RESTORE_BLOCKS_PER_TICK = 5000;
    private static final int SAVE_BLOCKS_PER_TICK = 25_000;
    private static final long MAX_SNAPSHOT_BLOCKS = 10_000_000L;

    private final ZenoPvPPlugin plugin;
    private Location lobbySpawn;
    private boolean restoring;
    private boolean saving;
    private Location lobbyPos1;
    private Location lobbyPos2;
    private String lastSnapshotWorld = "";

    public LobbyManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "config.yml"));
        lobbySpawn = Msg.readLocation(cfg, "lobby.spawn");
        if (lobbySpawn == null) {
            lobbySpawn = Msg.readLocation(cfg, "lobby");
        }
        lobbyPos1 = Msg.readLocation(cfg, "lobby.pos1");
        lobbyPos2 = Msg.readLocation(cfg, "lobby.pos2");
    }

    public boolean isLobbySet() {
        return lobbySpawn != null;
    }

    public Location lobbySpawn() {
        return lobbySpawn;
    }

    public void setLobby(Location location) {
        this.lobbySpawn = location.clone();
        save();
    }

    public void setLobbyPos1(Location location) {
        this.lobbyPos1 = location.clone();
        save();
        autoSnapshot();
    }

    public void setLobbyPos2(Location location) {
        this.lobbyPos2 = location.clone();
        save();
        autoSnapshot();
    }

    private void autoSnapshot() {
        if (regionSet()) {
            saveSnapshot();
        }
    }

    public int saveSnapshot() {
        return saveSnapshot(null);
    }

    public int saveSnapshot(CommandSender reporter) {
        if (!regionSet()) {
            return -1;
        }
        if (saving || restoring) {
            return -3;
        }
        World world = lobbyPos1.getWorld();
        int minX = Math.min(lobbyPos1.getBlockX(), lobbyPos2.getBlockX());
        int maxX = Math.max(lobbyPos1.getBlockX(), lobbyPos2.getBlockX());
        int minY = Math.max(world.getMinHeight(),
                Math.min(lobbyPos1.getBlockY(), lobbyPos2.getBlockY()));
        int maxY = Math.min(world.getMaxHeight() - 1,
                Math.max(lobbyPos1.getBlockY(), lobbyPos2.getBlockY()));
        int minZ = Math.min(lobbyPos1.getBlockZ(), lobbyPos2.getBlockZ());
        int maxZ = Math.max(lobbyPos1.getBlockZ(), lobbyPos2.getBlockZ());
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_SNAPSHOT_BLOCKS) {
            plugin.getLogger().warning("[zpvp] lobbybackup refused: region is " + volume
                    + " blocks (limit " + MAX_SNAPSHOT_BLOCKS + "). Re-select a smaller region"
                    + " with /zpvp lobbypos1 and /zpvp lobbypos2.");
            return -5;
        }
        File tmp = new File(plugin.getDataFolder(), BACKUP_FILE + ".tmp");
        File file = new File(plugin.getDataFolder(), BACKUP_FILE);
        BufferedWriter writer;
        try {
            writer = Files.newBufferedWriter(tmp.toPath(), StandardCharsets.UTF_8);
            writer.write("world " + world.getName());
            writer.newLine();
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save lobby snapshot: " + e.getMessage());
            return -1;
        }
        saving = true;
        new BukkitRunnable() {
            int cx = minX;
            int cy = minY;
            int cz = minZ;
            long count = 0;
            boolean done;

            @Override
            public void run() {
                try {
                    int budget = SAVE_BLOCKS_PER_TICK;
                    while (budget-- > 0 && !done) {
                        Block block = world.getBlockAt(cx, cy, cz);
                        writer.write(cx + ":" + cy + ":" + cz + ":" + block.getBlockData().getAsString());
                        writer.newLine();
                        count++;
                        cz++;
                        if (cz > maxZ) {
                            cz = minZ;
                            cy++;
                            if (cy > maxY) {
                                cy = minY;
                                cx++;
                                if (cx > maxX) {
                                    done = true;
                                }
                            }
                        }
                    }
                    if (done) {
                        writer.close();
                        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        cancel();
                        saving = false;
                        plugin.getLogger().info("Lobby snapshot saved (" + count + " blocks).");
                        if (reporter != null) {
                            Msg.send(reporter, "§aLobby snapshot saved (§e" + count + "§a blocks).");
                        }
                    }
                } catch (IOException e) {
                    cancel();
                    saving = false;
                    try {
                        writer.close();
                    } catch (IOException ignored) {
                    }
                    tmp.delete();
                    plugin.getLogger().severe("Could not save lobby snapshot: " + e.getMessage());
                    if (reporter != null) {
                        Msg.send(reporter, "§cCould not save lobby snapshot — check console.");
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return -6;
    }

    public String lastSnapshotWorld() {
        return lastSnapshotWorld;
    }

    public int restoreSnapshot(CommandSender reporter) {
        if (restoring || saving) {
            return -3;
        }
        File file = new File(plugin.getDataFolder(), BACKUP_FILE);
        if (!file.exists()) {
            return -1;
        }
        try {
            BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8);
            String first = reader.readLine();
            if (first == null) {
                closeQuietly(reader);
                return 0;
            }
            if (first.startsWith("world:")) {
                closeQuietly(reader);
                return restoreLegacy(file, reporter);
            }
            if (!first.startsWith("world ")) {
                closeQuietly(reader);
                lastSnapshotWorld = "";
                plugin.getLogger().warning("[zpvp] " + BACKUP_FILE
                        + " is missing its world header and is not a valid snapshot."
                        + " Run /zpvp lobbybackup again.");
                return -8;
            }
            String name = first.substring("world ".length()).trim();
            World world = resolveWorld(name);
            if (world == null) {
                closeQuietly(reader);
                return -2;
            }
            startStreamRestore(reader, world, reporter);
            return -4;
        } catch (IOException e) {
            plugin.getLogger().severe("[zpvp] Could not read lobby snapshot: " + e.getMessage());
            return -1;
        }
    }

    private World resolveWorld(String name) {
        lastSnapshotWorld = name == null ? "" : name;
        World world = Bukkit.getWorld(name == null ? "" : name);
        if (world != null) {
            return world;
        }
        for (World w : Bukkit.getWorlds()) {
            if (w.getName().equalsIgnoreCase(name)) {
                lastSnapshotWorld = w.getName();
                return w;
            }
        }
        List<String> loaded = new ArrayList<>();
        for (World w : Bukkit.getWorlds()) {
            loaded.add(w.getName());
        }
        plugin.getLogger().warning("[zpvp] Lobby snapshot world '" + name
                + "' is not loaded. Loaded worlds: " + loaded);
        return null;
    }

    private int restoreLegacy(File file, CommandSender reporter) {
        YamlConfiguration cfg;
        try {
            cfg = YamlConfiguration.loadConfiguration(file);
        } catch (Throwable t) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "[zpvp] lobbyrestore could not read " + BACKUP_FILE, t);
            return -1;
        }
        if (!cfg.contains("world")) {
            lastSnapshotWorld = "";
            plugin.getLogger().warning("[zpvp] " + BACKUP_FILE
                    + " has no world entry — the file is empty or corrupted. Run /zpvp lobbybackup again.");
            return -2;
        }
        World world = resolveWorld(cfg.getString("world", ""));
        if (world == null) {
            return -2;
        }
        List<String> entries = cfg.getStringList("blocks");
        if (entries.isEmpty()) {
            return 0;
        }
        restoring = true;
        new BukkitRunnable() {
            int index = 0;
            int restored = 0;

            @Override
            public void run() {
                int end = Math.min(entries.size(), index + RESTORE_BLOCKS_PER_TICK);
                for (; index < end; index++) {
                    String entry = entries.get(index);
                    String[] parts = entry.split(":", 4);
                    if (parts.length < 4) {
                        continue;
                    }
                    try {
                        int x = Integer.parseInt(parts[0]);
                        int y = Integer.parseInt(parts[1]);
                        int z = Integer.parseInt(parts[2]);
                        world.getBlockAt(x, y, z).setBlockData(Bukkit.createBlockData(parts[3]));
                        restored++;
                    } catch (RuntimeException e) {
                        plugin.getLogger().warning("Skipped bad lobby snapshot entry: " + entry);
                    }
                }
                if (index >= entries.size()) {
                    cancel();
                    restoring = false;
                    Msg.send(reporter, "§aLobby restored (§e" + restored + "§a blocks).");
                    plugin.getLogger().info("Lobby restore finished: " + restored + " blocks.");
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return entries.size();
    }

    private void startStreamRestore(BufferedReader reader, World world, CommandSender reporter) {
        restoring = true;
        new BukkitRunnable() {
            int restored = 0;

            @Override
            public void run() {
                try {
                    int budget = RESTORE_BLOCKS_PER_TICK;
                    while (budget-- > 0) {
                        String line = reader.readLine();
                        if (line == null) {
                            cancel();
                            restoring = false;
                            closeQuietly(reader);
                            Msg.send(reporter, "§aLobby restored (§e" + restored + "§a blocks).");
                            plugin.getLogger().info("Lobby restore finished: " + restored + " blocks.");
                            return;
                        }
                        String[] parts = line.split(":", 4);
                        if (parts.length < 4) {
                            continue;
                        }
                        try {
                            int x = Integer.parseInt(parts[0]);
                            int y = Integer.parseInt(parts[1]);
                            int z = Integer.parseInt(parts[2]);
                            world.getBlockAt(x, y, z).setBlockData(Bukkit.createBlockData(parts[3]));
                            restored++;
                        } catch (RuntimeException e) {
                            plugin.getLogger().warning("Skipped bad lobby snapshot entry: " + line);
                        }
                    }
                } catch (IOException e) {
                    cancel();
                    restoring = false;
                    closeQuietly(reader);
                    plugin.getLogger().severe("[zpvp] Lobby restore failed: " + e.getMessage());
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private static void closeQuietly(BufferedReader reader) {
        try {
            reader.close();
        } catch (IOException ignored) {
        }
    }

    public boolean regionSet() {
        return lobbyPos1 != null && lobbyPos2 != null
                && lobbyPos1.getWorld() != null && lobbyPos1.getWorld().equals(lobbyPos2.getWorld());
    }

    public boolean inLobbyRegion(Location loc) {
        if (!regionSet() || loc.getWorld() == null || !loc.getWorld().equals(lobbyPos1.getWorld())) {
            return false;
        }
        double minX = Math.min(lobbyPos1.getX(), lobbyPos2.getX());
        double maxX = Math.max(lobbyPos1.getX(), lobbyPos2.getX());
        double minY = Math.min(lobbyPos1.getY(), lobbyPos2.getY());
        double maxY = Math.max(lobbyPos1.getY(), lobbyPos2.getY());
        double minZ = Math.min(lobbyPos1.getZ(), lobbyPos2.getZ());
        double maxZ = Math.max(lobbyPos1.getZ(), lobbyPos2.getZ());
        return loc.getX() >= minX && loc.getX() <= maxX
                && loc.getY() >= minY && loc.getY() <= maxY
                && loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }

    private void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        if (lobbySpawn != null) {
            Msg.writeLocation(cfg, "lobby.spawn", lobbySpawn);
        }
        if (lobbyPos1 != null) {
            Msg.writeLocation(cfg, "lobby.pos1", lobbyPos1);
        }
        if (lobbyPos2 != null) {
            Msg.writeLocation(cfg, "lobby.pos2", lobbyPos2);
        }
        try {
            cfg.save(new File(plugin.getDataFolder(), "config.yml"));
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save lobby config: " + e.getMessage());
        }
    }

    public boolean isLobbyWorld(org.bukkit.World world) {
        return lobbySpawn != null && world.equals(lobbySpawn.getWorld());
    }

    public void toLobby(Player player) {
        if (lobbySpawn == null) {
            return;
        }
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        for (org.bukkit.potion.PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        player.setGameMode(GameMode.SURVIVAL);
        player.setHealth(player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        player.setFoodLevel(20);
        player.setFireTicks(0);
        player.teleport(lobbySpawn);
        giveLobbyItems(player);
    }

    private final java.util.Set<java.util.UUID> suppressedItems = new java.util.HashSet<>();

    public void suppressLobbyItems(java.util.UUID id) {
        suppressedItems.add(id);
    }

    public void allowLobbyItems(java.util.UUID id) {
        suppressedItems.remove(id);
    }

    public void giveLobbyItems(Player player) {
        giveLobbyItems(player, false);
    }

    public void giveLobbyItems(Player player, boolean force) {
        if (lobbySpawn == null) {
            return;
        }
        if (!force && suppressedItems.contains(player.getUniqueId())) {
            return;
        }
        player.getInventory().setItem(0, plugin.queues().queueItem());
        player.getInventory().setItem(1, plugin.queues().rankedQueueItem());
        player.getInventory().setItem(2, null);
        player.getInventory().setItem(3, null);
        player.getInventory().setItem(4, null);
        player.getInventory().setItem(8, Items.build(Material.BOOK, "§6§lKit Editor",
                List.of("§7Edit your kits", "§7Right-click to open"), "editor", ZenoPvPPlugin.ITEM_KEY));
        refreshPartyItem(player);
        plugin.vip().applyLobbyCosmetics(player);
    }

    public void refreshPartyItem(Player player) {
        if (lobbySpawn == null) {
            return;
        }
        Party party = plugin.parties().partyOf(player.getUniqueId());
        ItemStack item;
        if (party == null) {
            item = Items.build(Material.GOAT_HORN, "§6§lCreate a Party",
                    List.of("§7You are not in a party", "§7Right-click to create one"), "party", ZenoPvPPlugin.ITEM_KEY);
            ItemMeta hornMeta = item.getItemMeta();
            if (hornMeta instanceof org.bukkit.inventory.meta.MusicInstrumentMeta instrumentMeta) {
                try {
                    instrumentMeta.setInstrument(null);
                    item.setItemMeta(instrumentMeta);
                } catch (Throwable ignored) {
                }
            }
        } else {
            item = Items.build(Material.LECTERN, "§6§lYour Party §7(" + party.size() + ")",
                    List.of("§7Members: §e" + String.join(", ", party.memberNames()),
                            "§7Right-click to manage"), "party", ZenoPvPPlugin.ITEM_KEY);
            ItemMeta meta = item.getItemMeta();
            meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        player.getInventory().setItem(4, null);
        player.getInventory().setItem(7, item);
        player.updateInventory();
    }
}
