package club.pvp.vip;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.DyeColor;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerCosmetics {

    private static final class Global {
        int pattern = -1;
        int material = -1;
        int shield = -1;
    }

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Global> globals = new ConcurrentHashMap<>();
    private final Map<String, Cosmetics.ShieldDesign> custom = new TreeMap<>();
    private List<Cosmetics.ShieldDesign> designs = new ArrayList<>();

    public PlayerCosmetics(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    private File file() {
        return new File(plugin.getDataFolder(), "cosmetics.yml");
    }

    private void load() {
        designs.addAll(Cosmetics.SHIELDS);
        File f = file();
        if (!f.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        ConfigurationSection d = cfg.getConfigurationSection("designs");
        if (d != null) {
            for (String name : d.getKeys(false)) {
                ConfigurationSection s = d.getConfigurationSection(name);
                if (s == null) {
                    continue;
                }
                DyeColor base;
                try {
                    base = DyeColor.valueOf(s.getString("base", "RED"));
                } catch (IllegalArgumentException e) {
                    base = DyeColor.RED;
                }
                List<Pattern> patterns = new ArrayList<>();
                for (String raw : s.getStringList("patterns")) {
                    String[] parts = raw.split(":");
                    if (parts.length != 2) {
                        continue;
                    }
                    try {
                        patterns.add(new Pattern(DyeColor.valueOf(parts[0]),
                                PatternType.valueOf(parts[1])));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                custom.put(name.toLowerCase(),
                        new Cosmetics.ShieldDesign(name, base, patterns.toArray(new Pattern[0])));
            }
        }
        rebuild();
        ConfigurationSection p = cfg.getConfigurationSection("players");
        if (p != null) {
            for (String key : p.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    Global g = new Global();
                    g.pattern = p.getInt(key + ".pattern", -1);
                    g.material = p.getInt(key + ".material", -1);
                    g.shield = p.getInt(key + ".shield", -1);
                    globals.put(id, g);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private void rebuild() {
        List<Cosmetics.ShieldDesign> list = new ArrayList<>();
        for (Cosmetics.ShieldDesign preset : Cosmetics.SHIELDS) {
            Cosmetics.ShieldDesign over = custom.get(preset.name().toLowerCase());
            list.add(over != null ? over : preset);
        }
        for (Cosmetics.ShieldDesign d : custom.values()) {
            if (list.stream().noneMatch(x -> x.name().equalsIgnoreCase(d.name()))) {
                list.add(d);
            }
        }
        designs = list;
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Cosmetics.ShieldDesign design : custom.values()) {
            String base = "designs." + design.name();
            cfg.set(base + ".base", design.base().name());
            List<String> list = new ArrayList<>();
            for (Pattern pattern : design.patterns()) {
                list.add(pattern.getColor().name() + ":" + pattern.getPattern().name());
            }
            cfg.set(base + ".patterns", list);
        }
        for (Map.Entry<UUID, Global> e : globals.entrySet()) {
            Global g = e.getValue();
            if (g.pattern < 0 && g.material < 0 && g.shield < 0) {
                continue;
            }
            String base = "players." + e.getKey();
            cfg.set(base + ".pattern", g.pattern);
            cfg.set(base + ".material", g.material);
            cfg.set(base + ".shield", g.shield);
        }
        try {
            cfg.save(file());
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save cosmetics.yml: " + e.getMessage());
        }
    }

    public List<Cosmetics.ShieldDesign> designs() {
        return designs;
    }

    public Cosmetics.ShieldDesign design(int index) {
        return index >= 0 && index < designs.size() ? designs.get(index) : null;
    }

    public void saveDesign(Cosmetics.ShieldDesign design) {
        custom.put(design.name().toLowerCase(), design);
        rebuild();
        save();
    }

    public void deleteDesign(int index) {
        Cosmetics.ShieldDesign d = design(index);
        if (d == null) {
            return;
        }
        custom.remove(d.name().toLowerCase());
        rebuild();
        save();
    }

    private Global global(UUID id) {
        return globals.computeIfAbsent(id, k -> new Global());
    }

    public int trimPattern(UUID id) {
        return global(id).pattern;
    }

    public void setTrimPattern(UUID id, int value) {
        global(id).pattern = value;
        save();
    }

    public int trimMaterial(UUID id) {
        return global(id).material;
    }

    public void setTrimMaterial(UUID id, int value) {
        global(id).material = value;
        save();
    }

    public int shield(UUID id) {
        return global(id).shield;
    }

    public void setShield(UUID id, int value) {
        global(id).shield = value;
        save();
    }
}
