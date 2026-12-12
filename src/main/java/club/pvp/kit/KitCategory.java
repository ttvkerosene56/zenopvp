package club.pvp.kit;

import java.util.Locale;

public enum KitCategory {

    NORMAL,
    SUBTIERS,
    CUSTOMS;

    public String display() {
        if (this == SUBTIERS) {
            return "SubTiers";
        }
        return this == CUSTOMS ? "Kero's Customs" : "Normal";
    }

    public static KitCategory parse(String s) {
        if (s == null) {
            return null;
        }
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "normal" -> NORMAL;
            case "subtiers", "sub" -> SUBTIERS;
            case "customs", "custom" -> CUSTOMS;
            default -> null;
        };
    }
}
