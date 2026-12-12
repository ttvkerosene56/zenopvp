package club.pvp.kit;

import club.pvp.ZenoPvPPlugin;
import club.pvp.vip.Cosmetics;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerKits {

    private static final int CONTENT_SLOTS = 36;

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Map<String, Layout>> layouts = new HashMap<>();

    public PlayerKits(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public static final class Layout {
        public ItemStack[] contents = new ItemStack[CONTENT_SLOTS];
        public ItemStack offhand;
        public int[] trims = emptyTrims();
        public int shield = -1;
    }

    public static int[] emptyTrims() {
        return new int[]{-1, -1, -1, -1, -1, -1, -1, -1};
    }

    private Map<String, Layout> map(UUID player) {
        return layouts.computeIfAbsent(player, this::load);
    }

    private Map<String, Layout> load(UUID player) {
        Map<String, Layout> out = new HashMap<>();
        File file = new File(new File(plugin.getDataFolder(), "playerkits"), player + ".yml");
        if (!file.exists()) {
            return out;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = cfg.getConfigurationSection("kits");
        if (root == null) {
            return out;
        }
        for (String kitName : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(kitName);
            if (s == null) {
                continue;
            }
            Layout layout = new Layout();
            for (String key : s.getKeys(false)) {
                try {
                    layout.contents[Integer.parseInt(key)] = s.getItemStack(key);
                } catch (NumberFormatException ignored) {
                }
            }
            layout.offhand = s.getItemStack("offhand");
            if (s.contains("trims")) {
                List<Integer> stored = s.getIntegerList("trims");
                for (int i = 0; i < 8 && i < stored.size(); i++) {
                    layout.trims[i] = stored.get(i);
                }
            } else if (s.contains("trim")) {
                int legacy = s.getInt("trim", -1);
                if (legacy >= 0 && legacy < Cosmetics.TRIMS.size()) {
                    Cosmetics.TrimPreset preset = Cosmetics.TRIMS.get(legacy);
                    int p = Cosmetics.patternIndexOf(preset.pattern());
                    int m = Cosmetics.materialIndexOf(preset.material());
                    for (int i = 0; i < 4; i++) {
                        layout.trims[i * 2] = p;
                        layout.trims[i * 2 + 1] = m;
                    }
                }
            }
            layout.shield = s.getInt("shield", -1);
            out.put(kitName.toLowerCase(), layout);
        }
        return out;
    }

    public boolean hasLayout(UUID player, String kitName) {
        return map(player).containsKey(kitName.toLowerCase());
    }

    public ItemStack[] contents(UUID player, Kit kit) {
        Layout stored = map(player).get(kit.name().toLowerCase());
        return stored != null ? sanitize(stored.contents, kit) : kit.contents();
    }

    public ItemStack offhand(UUID player, Kit kit) {
        Layout stored = map(player).get(kit.name().toLowerCase());
        if (stored != null && stored.offhand != null && stored.offhand.getType() == kit.offhandType()) {
            return stored.offhand;
        }
        return kit.offhand();
    }

    private ItemStack[] sanitize(ItemStack[] stored, Kit kit) {
        Map<Material, Integer> allowed = new HashMap<>();
        for (ItemStack it : kit.contents()) {
            if (it != null && !it.getType().isAir()) {
                allowed.merge(it.getType(), it.getAmount(), Integer::sum);
            }
        }
        ItemStack[] out = new ItemStack[stored.length];
        for (int i = 0; i < stored.length; i++) {
            ItemStack it = stored[i];
            if (it == null || it.getType().isAir()) {
                continue;
            }
            Integer left = allowed.get(it.getType());
            if (left == null || left <= 0) {
                continue;
            }
            allowed.put(it.getType(), left - 1);
            out[i] = it;
        }
        return out;
    }

    public int[] trims(UUID player, String kitName) {
        Layout stored = map(player).get(kitName.toLowerCase());
        return stored != null ? stored.trims.clone() : emptyTrims();
    }

    public int shieldIndex(UUID player, String kitName) {
        Layout stored = map(player).get(kitName.toLowerCase());
        return stored != null ? stored.shield : -1;
    }

    public void save(UUID player, String kitName, ItemStack[] contents, int[] trims, int shield) {
        Layout layout = new Layout();
        layout.contents = contents;
        layout.trims = trims != null && trims.length == 8 ? trims.clone() : emptyTrims();
        layout.shield = shield;
        map(player).put(kitName.toLowerCase(), layout);
        File dir = new File(plugin.getDataFolder(), "playerkits");
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().severe("Could not create playerkits folder");
            return;
        }
        YamlConfiguration cfg = new YamlConfiguration();
        String base = "kits." + kitName.toLowerCase();
        for (int i = 0; i < contents.length && i < CONTENT_SLOTS; i++) {
            if (contents[i] != null) {
                cfg.set(base + "." + i, contents[i]);
            }
        }
        boolean anyTrim = false;
        for (int t : layout.trims) {
            if (t >= 0) {
                anyTrim = true;
                break;
            }
        }
        if (anyTrim) {
            List<Integer> trimList = new ArrayList<>();
            for (int t : layout.trims) {
                trimList.add(t);
            }
            cfg.set(base + ".trims", trimList);
        }
        if (shield >= 0) {
            cfg.set(base + ".shield", shield);
        }
        try {
            cfg.save(new File(dir, player + ".yml"));
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save kit layout for " + player + ": " + e.getMessage());
        }
    }

    public void resetAllForKit(String kitName) {
        String key = kitName.toLowerCase();
        for (UUID id : new HashSet<>(layouts.keySet())) {
            Map<String, Layout> stored = layouts.get(id);
            if (stored != null) {
                stored.remove(key);
            }
        }
        File dir = new File(plugin.getDataFolder(), "playerkits");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            if (!cfg.contains("kits." + key)) {
                continue;
            }
            cfg.set("kits." + key, null);
            try {
                cfg.save(file);
            } catch (IOException e) {
                plugin.getLogger().severe("Could not reset kit layouts in " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    public void reset(UUID player, String kitName) {
        if (map(player).remove(kitName.toLowerCase()) == null) {
            return;
        }
        File file = new File(new File(plugin.getDataFolder(), "playerkits"), player + ".yml");
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        cfg.set("kits." + kitName.toLowerCase(), null);
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not reset kit layout for " + player + ": " + e.getMessage());
        }
    }
}
