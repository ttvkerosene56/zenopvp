package club.pvp.vip;

import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

import java.util.List;

public final class Cosmetics {

    public record TrimPreset(String name, TrimPattern pattern, TrimMaterial material, Material icon) {
    }

    public record ShieldDesign(String name, DyeColor base, Pattern[] patterns) {
    }

    public static final List<TrimPreset> TRIMS = List.of(
            new TrimPreset("Coast Iron", TrimPattern.COAST, TrimMaterial.IRON, Material.IRON_INGOT),
            new TrimPreset("Sentry Gold", TrimPattern.SENTRY, TrimMaterial.GOLD, Material.GOLD_INGOT),
            new TrimPreset("Dune Diamond", TrimPattern.DUNE, TrimMaterial.DIAMOND, Material.DIAMOND),
            new TrimPreset("Wild Copper", TrimPattern.WILD, TrimMaterial.COPPER, Material.COPPER_INGOT),
            new TrimPreset("Tide Lapis", TrimPattern.TIDE, TrimMaterial.LAPIS, Material.LAPIS_LAZULI),
            new TrimPreset("Spire Emerald", TrimPattern.SPIRE, TrimMaterial.EMERALD, Material.EMERALD),
            new TrimPreset("Amethyst Silence", TrimPattern.SILENCE, TrimMaterial.AMETHYST, Material.AMETHYST_SHARD),
            new TrimPreset("Iron Flow", TrimPattern.FLOW, TrimMaterial.IRON, Material.IRON_INGOT));

    public static final List<ShieldDesign> SHIELDS = List.of(
            new ShieldDesign("Spartan", DyeColor.RED, new Pattern[]{
                    new Pattern(DyeColor.WHITE, PatternType.RHOMBUS),
                    new Pattern(DyeColor.WHITE, PatternType.STRIPE_MIDDLE)}),
            new ShieldDesign("Royal", DyeColor.BLUE, new Pattern[]{
                    new Pattern(DyeColor.YELLOW, PatternType.CIRCLE),
                    new Pattern(DyeColor.YELLOW, PatternType.STRIPE_MIDDLE)}),
            new ShieldDesign("Creeper", DyeColor.GREEN, new Pattern[]{
                    new Pattern(DyeColor.BLACK, PatternType.valueOf("CREEPER_CHARGE"))}),
            new ShieldDesign("Shadow", DyeColor.BLACK, new Pattern[]{
                    new Pattern(DyeColor.GRAY, PatternType.GRADIENT),
                    new Pattern(DyeColor.WHITE, PatternType.RHOMBUS)}),
            new ShieldDesign("Kerosene's Golden Dusk", DyeColor.YELLOW, new Pattern[]{
                    new Pattern(DyeColor.ORANGE, PatternType.GRADIENT_UP),
                    new Pattern(DyeColor.YELLOW, PatternType.CIRCLE),
                    new Pattern(DyeColor.RED, PatternType.valueOf("HALF_BOTTOM"))}));

    private Cosmetics() {
    }

    public static void applyTrim(ItemStack piece, TrimPreset preset) {
        ItemMeta meta = piece.getItemMeta();
        if (meta != null) {
            ((org.bukkit.inventory.meta.ArmorMeta) meta).setTrim(
                    new ArmorTrim(preset.material(), preset.pattern()));
            piece.setItemMeta(meta);
        }
    }

    public static ItemStack shieldItem(ShieldDesign design) {
        ItemStack shield = new ItemStack(Material.SHIELD);
        BlockStateMeta meta = (BlockStateMeta) shield.getItemMeta();
        org.bukkit.block.Banner banner = (org.bukkit.block.Banner) meta.getBlockState();
        banner.setBaseColor(design.base());
        for (Pattern pattern : design.patterns()) {
            banner.addPattern(pattern);
        }
        meta.setBlockState(banner);
        meta.setDisplayName("§6" + design.name() + " Shield");
        shield.setItemMeta(meta);
        return shield;
    }
}
