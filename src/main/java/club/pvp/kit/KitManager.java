package club.pvp.kit;

import club.pvp.ZenoPvPPlugin;
import club.pvp.arena.ArenaType;
import club.pvp.util.Items;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class KitManager {

    private static final String[] SEED_KITS = { "axe.yml", "spear_mace.yml", "smp.yml", "pot.yml",
            "nethpot.yml", "mace.yml", "vanilla.yml", "uhc.yml", "sword.yml",
            "sub-speed.yml", "sub-creeper.yml", "sub-diasmp.yml", "sub-bow.yml",
            "sub-cart_lt.yml", "sub-cart_ht.yml", "sub-diamond_crystal.yml", "sub-ogv.yml" };

    private final ZenoPvPPlugin plugin;
    private final Map<String, Kit> kits = new LinkedHashMap<>();

    public KitManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        extractSeedKits();
        load();
        createDefaults();
        saveMissingFiles();
    }

    public Map<String, Kit> kits() {
        return kits;
    }

    public Kit get(String name) {
        return kits.get(name.toLowerCase());
    }

    public Kit getFlexible(String input) {
        Kit kit = get(input);
        if (kit != null) {
            return kit;
        }
        return get(input.toLowerCase(Locale.ROOT).replace('_', ' ').trim());
    }

    public Kit byDisplay(String display) {
        String key = display.toLowerCase().trim();
        for (Kit kit : kits.values()) {
            if (kit.display().toLowerCase().trim().equals(key)) {
                return kit;
            }
        }
        return null;
    }

    public void create(String name, Material icon, ArenaType type, KitCategory category) {
        Kit kit = new Kit(name, icon, type, new ItemStack[36], new ItemStack[4]);
        kit.setCategory(category);
        kits.put(name.toLowerCase(), kit);
        saveAll();
    }

    public ItemStack iconItem(Kit kit) {
        ItemStack item = new ItemStack(kit.icon());
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§f" + kit.display());
        meta.setLore(List.of("§7Click to queue!"));
        item.setItemMeta(meta);
        return item;
    }

    private void load() {
        File dir = new File(plugin.getDataFolder(), "kits");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) {
            return;
        }
        int loaded = 0;
        for (File file : files) {
            YamlConfiguration cfg = new YamlConfiguration();
            try {
                cfg.load(file);
            } catch (Exception e) {
                plugin.getLogger().severe("[kits] Could not parse " + file.getName()
                        + " — kit fell back to its seed. Fix or delete this file: " + e.getMessage());
                continue;
            }
            ConfigurationSection s = cfg.getConfigurationSection("kit");
            if (s == null) {
                plugin.getLogger().severe("[kits] " + file.getName()
                        + " has no 'kit:' section — kit fell back to its seed. Fix or delete this file.");
                continue;
            }
            String fileName = file.getName().substring(0, file.getName().length() - 4);
            String stored = s.getString("name", fileName);
            if (stored.equalsIgnoreCase("sub:bedpvp")) {
                continue;
            }
            Kit kit = Kit.loadFrom(stored, s);
            kit.setFirstTo(s.getInt("firstTo", defaultFirstTo(stored)));
            kit.setSpeed(s.getBoolean("speed", stored.equalsIgnoreCase("sub:speed")));
            warnBrokenItems(file.getName(), "contents", s.getConfigurationSection("contents"));
            warnBrokenItems(file.getName(), "armor", s.getConfigurationSection("armor"));
            kits.put(stored.toLowerCase(), kit);
            loaded++;
        }
        plugin.getLogger().info("[kits] Loaded " + loaded + " kit" + (loaded == 1 ? "" : "s")
                + " from " + dir.getPath());
    }

    private void warnBrokenItems(String file, String which, ConfigurationSection c) {
        if (c == null) {
            return;
        }
        for (String k : c.getKeys(false)) {
            if (c.getItemStack(k) == null) {
                plugin.getLogger().warning("[kits] " + file + ": " + which + " slot " + k
                        + " could not be read on this server version and was skipped.");
            }
        }
    }

    private void saveMissingFiles() {
        File dir = new File(plugin.getDataFolder(), "kits");
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().severe("Could not create kits folder");
            return;
        }
        for (Kit kit : kits.values()) {
            File file = new File(dir, fileName(kit.name()));
            if (!file.exists()) {
                writeKit(kit, file);
            }
        }
    }

    public void saveAll() {
        File dir = new File(plugin.getDataFolder(), "kits");
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().severe("Could not create kits folder");
            return;
        }
        for (Kit kit : kits.values()) {
            writeKit(kit, new File(dir, fileName(kit.name())));
        }
    }

    private void writeKit(Kit kit, File file) {
        if (file.exists()) {
            File backup = new File(file.getParentFile(), file.getName() + ".bak");
            try {
                Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                plugin.getLogger().warning("[kits] Could not back up " + file.getName() + ": " + e.getMessage());
            }
        }
        YamlConfiguration cfg = new YamlConfiguration();
        kit.saveTo(cfg, "kit");
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save kit " + kit.name() + ": " + e.getMessage());
        }
    }

    private static ItemStack item(Material m, int amount, Enchantment ench, int level) {
        ItemStack it = new ItemStack(m, amount);
        if (ench != null) {
            it.addUnsafeEnchantment(ench, level);
        }
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            it.setItemMeta(meta);
        }
        return it;
    }

    private static Object[] ench(Object... pairs) {
        return pairs;
    }

    private static ItemStack enchanted(Material m, Object... pairs) {
        ItemStack it = new ItemStack(m);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            it.addUnsafeEnchantment((Enchantment) pairs[i], (Integer) pairs[i + 1]);
        }
        return it;
    }

    private static ItemStack splash(PotionType type) {
        return splash(type, null);
    }

    private static ItemStack splash(PotionType type, Integer durationTicks) {
        ItemStack potion = new ItemStack(Material.SPLASH_POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.setBasePotionType(type);
        if (durationTicks != null) {
            for (PotionEffect effect : type.getPotionEffects()) {
                if (!effect.getType().isInstant()) {
                    meta.addCustomEffect(new PotionEffect(effect.getType(), durationTicks,
                            effect.getAmplifier(), effect.isAmbient(), effect.hasParticles(), effect.hasIcon()), true);
                }
            }
        }
        potion.setItemMeta(meta);
        return potion;
    }

    private static ItemStack timedSplash(PotionType type) {
        return splash(type, 20 * 60 * 8);
    }

    public static ItemStack goldenHead(int amount) {
        ItemStack head = Items.build(Material.PLAYER_HEAD, "§6Golden Head",
                List.of("§7Right-click to eat", "§8UHC golden head"), "goldenhead", ZenoPvPPlugin.ITEM_KEY);
        head.setAmount(Math.max(1, amount));
        return head;
    }

    private static Kit withFirstTo(Kit kit, int firstTo) {
        kit.setFirstTo(firstTo);
        return kit;
    }

    private static int defaultFirstTo(String kitName) {
        return switch (kitName.toLowerCase()) {
            case "sword" -> 2;
            case "axe" -> 3;
            case "pot", "nethpot" -> 2;
            default -> 1;
        };
    }

    private static String fileName(String kitName) {
        return kitName.toLowerCase().replace(':', '-').replace(' ', '_') + ".yml";
    }

    private void extractSeedKits() {
        File dir = new File(plugin.getDataFolder(), "kits");
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }
        for (String name : SEED_KITS) {
            File target = new File(dir, name);
            if (target.exists() || plugin.getResource("kits/" + name) == null) {
                continue;
            }
            plugin.saveResource("kits/" + name, false);
        }
    }

    private void createDefaults() {
        seed("spear mace", new Kit("Spear Mace", Material.NETHERITE_SPEAR, ArenaType.NORMAL,
                    inv(
                            enchanted(Material.NETHERITE_SPEAR, ench(Enchantment.LUNGE, 3,
                                    Enchantment.SHARPNESS, 5,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            enchanted(Material.MACE, ench(Enchantment.DENSITY, 5,
                                    Enchantment.WIND_BURST, 1,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            enchanted(Material.NETHERITE_SWORD, ench(Enchantment.SHARPNESS, 5,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            enchanted(Material.NETHERITE_AXE, ench(Enchantment.SHARPNESS, 5,
                                    Enchantment.EFFICIENCY, 5,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            item(Material.SHIELD, 1, null, 0),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_SWIFTNESS),
                            splash(PotionType.STRONG_STRENGTH),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_HEALING),
                            splash(PotionType.STRONG_SWIFTNESS),
                            splash(PotionType.STRONG_SWIFTNESS),
                            splash(PotionType.STRONG_STRENGTH),
                            splash(PotionType.STRONG_STRENGTH)),
                    armor(
                            enchanted(Material.DIAMOND_HELMET, ench(Enchantment.PROTECTION, 4,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            enchanted(Material.DIAMOND_CHESTPLATE, ench(Enchantment.PROTECTION, 4,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            enchanted(Material.DIAMOND_LEGGINGS, ench(Enchantment.PROTECTION, 4,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1)),
                            enchanted(Material.DIAMOND_BOOTS, ench(Enchantment.PROTECTION, 4,
                                    Enchantment.UNBREAKING, 3,
                                    Enchantment.MENDING, 1,
                                    Enchantment.FEATHER_FALLING, 4))),
                    new ItemStack(Material.TOTEM_OF_UNDYING)));
        seed("sword", withFirstTo(new Kit("Sword", Material.DIAMOND_SWORD, ArenaType.NORMAL,
                inv(
                        enchanted(Material.DIAMOND_SWORD, ench(Enchantment.SHARPNESS, 3,
                                Enchantment.UNBREAKING, 3))),
                armor(
                        enchanted(Material.DIAMOND_HELMET, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_CHESTPLATE, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_LEGGINGS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_BOOTS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)))), 2));
        seed("axe", withFirstTo(new Kit("Axe", Material.DIAMOND_AXE, ArenaType.NORMAL,
                new ItemStack[36], new ItemStack[4]), 3));
        seed("mace", new Kit("Mace", Material.MACE, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("uhc", new Kit("UHC", Material.GOLDEN_APPLE, ArenaType.NORMAL,
                inv(
                        enchanted(Material.DIAMOND_SWORD, ench(Enchantment.SHARPNESS, 4)),
                        enchanted(Material.DIAMOND_AXE, ench(Enchantment.SHARPNESS, 1)),
                        enchanted(Material.BOW, ench(Enchantment.POWER, 4)),
                        enchanted(Material.CROSSBOW, ench(Enchantment.QUICK_CHARGE, 1)),
                        enchanted(Material.DIAMOND_PICKAXE, ench(Enchantment.EFFICIENCY, 4)),
                        item(Material.GOLDEN_APPLE, 16, null, 0),
                        goldenHead(3),
                        new ItemStack(Material.ARROW, 16),
                        new ItemStack(Material.WATER_BUCKET, 4),
                        new ItemStack(Material.LAVA_BUCKET, 2),
                        item(Material.COBWEB, 8, null, 0),
                        new ItemStack(Material.OAK_PLANKS, 64),
                        new ItemStack(Material.OAK_PLANKS, 64)),
                armor(
                        enchanted(Material.DIAMOND_HELMET, ench(Enchantment.PROTECTION, 3)),
                        enchanted(Material.DIAMOND_CHESTPLATE, ench(Enchantment.PROTECTION, 3)),
                        enchanted(Material.DIAMOND_LEGGINGS, ench(Enchantment.PROTECTION, 2)),
                        enchanted(Material.DIAMOND_BOOTS, ench(Enchantment.PROTECTION, 3))),
                new ItemStack(Material.SHIELD)));
        seed("nethpot", withFirstTo(new Kit("NethPot", Material.NETHERITE_HELMET, ArenaType.NORMAL,
                inv(
                        enchanted(Material.NETHERITE_SWORD, ench(Enchantment.SHARPNESS, 5)),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING)),
                armor(
                        enchanted(Material.NETHERITE_HELMET, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_CHESTPLATE, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_LEGGINGS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_BOOTS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1))),
                item(Material.GOLDEN_APPLE, 64, null, 0)), 2));
        seed("pot", withFirstTo(new Kit("Pot", Material.POTION, ArenaType.NORMAL,
                inv(
                        enchanted(Material.DIAMOND_SWORD, ench(Enchantment.SHARPNESS, 5)),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        timedSplash(PotionType.SWIFTNESS),
                        timedSplash(PotionType.SWIFTNESS),
                        timedSplash(PotionType.SWIFTNESS),
                        timedSplash(PotionType.STRENGTH),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        timedSplash(PotionType.SWIFTNESS),
                        timedSplash(PotionType.SWIFTNESS),
                        timedSplash(PotionType.SWIFTNESS),
                        timedSplash(PotionType.STRENGTH),
                        timedSplash(PotionType.STRENGTH),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING),
                        splash(PotionType.STRONG_HEALING)),
                armor(
                        enchanted(Material.DIAMOND_HELMET, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_CHESTPLATE, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_LEGGINGS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_BOOTS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3))),
                new ItemStack(Material.COOKED_BEEF, 8)), 2));
        seed("smp", new Kit("SMP", Material.SHIELD, ArenaType.NORMAL,
                inv(
                        enchanted(Material.NETHERITE_SWORD, ench(Enchantment.SHARPNESS, 5,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_SWORD, ench(Enchantment.SHARPNESS, 5,
                                Enchantment.KNOCKBACK, 1,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_AXE, ench(Enchantment.SHARPNESS, 5,
                                Enchantment.EFFICIENCY, 5,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        new ItemStack(Material.TOTEM_OF_UNDYING),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_SWIFTNESS),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        timedSplash(PotionType.STRONG_STRENGTH),
                        splash(PotionType.LONG_FIRE_RESISTANCE),
                        splash(PotionType.LONG_FIRE_RESISTANCE),
                        item(Material.GOLDEN_APPLE, 64, null, 0),
                        item(Material.GOLDEN_APPLE, 64, null, 0),
                        new ItemStack(Material.ENDER_PEARL, 16),
                        new ItemStack(Material.ENDER_PEARL, 16),
                        new ItemStack(Material.EXPERIENCE_BOTTLE, 64)),
                armor(
                        enchanted(Material.NETHERITE_HELMET, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_CHESTPLATE, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_LEGGINGS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1)),
                        enchanted(Material.NETHERITE_BOOTS, ench(Enchantment.PROTECTION, 4,
                                Enchantment.UNBREAKING, 3,
                                Enchantment.MENDING, 1))),
                enchanted(Material.SHIELD, ench(Enchantment.UNBREAKING, 3,
                        Enchantment.MENDING, 1))));
        seed("vanilla", new Kit("Vanilla", Material.END_CRYSTAL, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("cart lt", new Kit("sub:Cart LT", Material.TNT_MINECART, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("cart ht", new Kit("sub:Cart HT", Material.TNT_MINECART, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("diasmp", new Kit("sub:DiaSMP", Material.CHORUS_FRUIT, ArenaType.NORMAL,
                new ItemStack[36], new ItemStack[4]));
        seed("bow", new Kit("sub:Bow", Material.BOW, ArenaType.TERRAIN,
                inv(
                        enchanted(Material.BOW, ench(Enchantment.POWER, 2,
                                Enchantment.INFINITY, 1,
                                Enchantment.UNBREAKING, 3)),
                        new ItemStack(Material.ARROW)),
                armor(
                        enchanted(Material.IRON_HELMET, ench(Enchantment.PROTECTION, 3)),
                        enchanted(Material.IRON_CHESTPLATE, ench(Enchantment.PROTECTION, 3)),
                        enchanted(Material.IRON_LEGGINGS, ench(Enchantment.PROTECTION, 3)),
                        enchanted(Material.IRON_BOOTS, ench(Enchantment.PROTECTION, 3)))));
        seed("creeper", new Kit("sub:Creeper", Material.CREEPER_SPAWN_EGG, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("diamond crystal", new Kit("sub:Diamond Crystal", Material.END_CRYSTAL, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("ogv", new Kit("sub:OGV", Material.ENCHANTED_GOLDEN_APPLE, ArenaType.TERRAIN,
                new ItemStack[36], new ItemStack[4]));
        seed("speed", withFirstTo(new Kit("sub:Speed", Material.POTION, ArenaType.NORMAL,
                inv(
                        enchanted(Material.DIAMOND_SWORD, ench(Enchantment.SHARPNESS, 2,
                                Enchantment.UNBREAKING, 3))),
                armor(
                        enchanted(Material.DIAMOND_HELMET, ench(Enchantment.PROTECTION, 3,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_CHESTPLATE, ench(Enchantment.PROTECTION, 3,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.IRON_LEGGINGS, ench(Enchantment.PROTECTION, 3,
                                Enchantment.UNBREAKING, 3)),
                        enchanted(Material.DIAMOND_BOOTS, ench(Enchantment.PROTECTION, 3,
                                Enchantment.UNBREAKING, 3)))), 1));

    }

    private void seed(String display, Kit kit) {
        if (byDisplay(display) == null) {
            kits.putIfAbsent(kit.name().toLowerCase(), kit);
        }
    }

    private static ItemStack[] inv(ItemStack... items) {
        ItemStack[] contents = new ItemStack[36];
        System.arraycopy(items, 0, contents, 0, Math.min(items.length, 36));
        return contents;
    }

    private static ItemStack[] armor(ItemStack... pieces) {
        ItemStack[] armor = new ItemStack[4];
        System.arraycopy(pieces, 0, armor, 0, Math.min(pieces.length, 4));
        return armor;
    }
}
