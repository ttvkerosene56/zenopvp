package club.pvp.kit;

import club.pvp.arena.ArenaType;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import java.util.Locale;

public final class Kit {

    private final String name;
    private Material icon;
    private ArenaType arenaType;
    private ItemStack[] contents;
    private ItemStack[] armor;
    private ItemStack offhand;
    private int firstTo = 1;
    private boolean speed;
    private KitCategory category = KitCategory.NORMAL;

    public Kit(String name, Material icon, ArenaType arenaType, ItemStack[] contents, ItemStack[] armor) {
        this(name, icon, arenaType, contents, armor, null);
    }

    public Kit(String name, Material icon, ArenaType arenaType, ItemStack[] contents, ItemStack[] armor,
               ItemStack offhand) {
        this.name = name;
        this.icon = icon;
        this.arenaType = arenaType;
        this.contents = contents;
        this.armor = armor;
        this.offhand = offhand;
    }

    public String display() {
        if (name.startsWith("sub:")) {
            return name.substring(4);
        }
        if (name.startsWith("kero:")) {
            return name.substring(5);
        }
        return name;
    }

    public boolean isSubtier() {
        return category == KitCategory.SUBTIERS || name.startsWith("sub:");
    }

    public boolean isCustom() {
        return category == KitCategory.CUSTOMS || name.startsWith("kero:");
    }

    public String eloKey() {
        return name.toLowerCase(Locale.ROOT).startsWith("sub:cart") ? "cart" : name;
    }

    public String name() {
        return name;
    }

    public Material icon() {
        return icon;
    }

    public void setIcon(Material icon) {
        this.icon = icon;
    }

    public ArenaType arenaType() {
        return arenaType;
    }

    public void setArenaType(ArenaType arenaType) {
        this.arenaType = arenaType;
    }

    public ItemStack[] contents() {
        return contents;
    }

    public ItemStack[] armor() {
        return armor;
    }

    public void setContents(ItemStack[] contents) {
        this.contents = contents;
    }

    public void setArmor(ItemStack[] armor) {
        this.armor = armor;
    }

    public ItemStack offhand() {
        return offhand;
    }

    public void setOffhand(ItemStack offhand) {
        this.offhand = offhand;
    }

    public int firstTo() {
        return firstTo;
    }

    public void setFirstTo(int firstTo) {
        this.firstTo = Math.max(1, firstTo);
    }

    public boolean speed() {
        return speed;
    }

    public void setSpeed(boolean speed) {
        this.speed = speed;
    }

    public KitCategory category() {
        return category;
    }

    public void setCategory(KitCategory category) {
        this.category = category == null ? KitCategory.NORMAL : category;
    }

    public void saveTo(YamlConfiguration cfg, String path) {
        cfg.set(path + ".name", name);
        cfg.set(path + ".icon", icon.name());
        cfg.set(path + ".arenaType", arenaType.name());
        cfg.set(path + ".firstTo", firstTo);
        cfg.set(path + ".speed", speed);
        cfg.set(path + ".category", category.name());
        for (int i = 0; i < contents.length; i++) {
            cfg.set(path + ".contents." + i, contents[i]);
        }
        for (int i = 0; i < armor.length; i++) {
            cfg.set(path + ".armor." + i, armor[i]);
        }
        if (offhand != null) {
            cfg.set(path + ".offhand", offhand);
        }
    }

    public static Kit loadFrom(String name, ConfigurationSection s) {
        Material icon = Material.matchMaterial(s.getString("icon", "STONE_SWORD"));
        ArenaType type = ArenaType.parse(s.getString("arenaType", "NORMAL"));
        if (type == null) {
            type = ArenaType.NORMAL;
        }
        ItemStack[] contents = new ItemStack[36];
        ConfigurationSection c = s.getConfigurationSection("contents");
        if (c != null) {
            for (String k : c.getKeys(false)) {
                try {
                    contents[Integer.parseInt(k)] = c.getItemStack(k);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        ItemStack[] armor = new ItemStack[4];
        ConfigurationSection a = s.getConfigurationSection("armor");
        if (a != null) {
            for (String k : a.getKeys(false)) {
                try {
                    armor[Integer.parseInt(k)] = a.getItemStack(k);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        Kit kit = new Kit(name, icon, type, contents, armor);
        kit.setOffhand(s.getItemStack("offhand"));
        kit.setFirstTo(s.getInt("firstTo", 1));
        KitCategory cat = KitCategory.parse(s.getString("category"));
        if (cat == null) {
            String lower = name.toLowerCase(Locale.ROOT);
            cat = lower.startsWith("sub:") ? KitCategory.SUBTIERS
                    : lower.startsWith("kero:") ? KitCategory.CUSTOMS : KitCategory.NORMAL;
        }
        kit.setCategory(cat);
        return kit;
    }
}
