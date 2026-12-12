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

    public record TrimPatternChoice(String name, TrimPattern pattern) {
    }

    public record TrimMaterialChoice(String name, TrimMaterial material, Material icon) {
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

    public static final List<TrimPatternChoice> PATTERNS = List.of(
            new TrimPatternChoice("Bolt", TrimPattern.BOLT),
            new TrimPatternChoice("Coast", TrimPattern.COAST),
            new TrimPatternChoice("Dune", TrimPattern.DUNE),
            new TrimPatternChoice("Eye", TrimPattern.EYE),
            new TrimPatternChoice("Flow", TrimPattern.FLOW),
            new TrimPatternChoice("Host", TrimPattern.HOST),
            new TrimPatternChoice("Raiser", TrimPattern.RAISER),
            new TrimPatternChoice("Rib", TrimPattern.RIB),
            new TrimPatternChoice("Sentry", TrimPattern.SENTRY),
            new TrimPatternChoice("Shaper", TrimPattern.SHAPER),
            new TrimPatternChoice("Silence", TrimPattern.SILENCE),
            new TrimPatternChoice("Snout", TrimPattern.SNOUT),
            new TrimPatternChoice("Spire", TrimPattern.SPIRE),
            new TrimPatternChoice("Tide", TrimPattern.TIDE),
            new TrimPatternChoice("Vex", TrimPattern.VEX),
            new TrimPatternChoice("Ward", TrimPattern.WARD),
            new TrimPatternChoice("Wayfinder", TrimPattern.WAYFINDER),
            new TrimPatternChoice("Wild", TrimPattern.WILD));

    public static final List<TrimMaterialChoice> MATERIALS = List.of(
            new TrimMaterialChoice("Quartz", TrimMaterial.QUARTZ, Material.QUARTZ),
            new TrimMaterialChoice("Iron", TrimMaterial.IRON, Material.IRON_INGOT),
            new TrimMaterialChoice("Copper", TrimMaterial.COPPER, Material.COPPER_INGOT),
            new TrimMaterialChoice("Gold", TrimMaterial.GOLD, Material.GOLD_INGOT),
            new TrimMaterialChoice("Emerald", TrimMaterial.EMERALD, Material.EMERALD),
            new TrimMaterialChoice("Diamond", TrimMaterial.DIAMOND, Material.DIAMOND),
            new TrimMaterialChoice("Lapis", TrimMaterial.LAPIS, Material.LAPIS_LAZULI),
            new TrimMaterialChoice("Amethyst", TrimMaterial.AMETHYST, Material.AMETHYST_SHARD),
            new TrimMaterialChoice("Netherite", TrimMaterial.NETHERITE, Material.NETHERITE_INGOT),
            new TrimMaterialChoice("Redstone", TrimMaterial.REDSTONE, Material.REDSTONE),
            new TrimMaterialChoice("Resin", TrimMaterial.RESIN, Material.RESIN_CLUMP));

    private Cosmetics() {
    }

    public static int patternIndexOf(TrimPattern pattern) {
        for (int i = 0; i < PATTERNS.size(); i++) {
            if (PATTERNS.get(i).pattern() == pattern) {
                return i;
            }
        }
        return -1;
    }

    public static int materialIndexOf(TrimMaterial material) {
        for (int i = 0; i < MATERIALS.size(); i++) {
            if (MATERIALS.get(i).material() == material) {
                return i;
            }
        }
        return -1;
    }

    public static void applyTrim(ItemStack piece, TrimPattern pattern, TrimMaterial material) {
        if (piece.getItemMeta() instanceof org.bukkit.inventory.meta.ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(material, pattern));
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
