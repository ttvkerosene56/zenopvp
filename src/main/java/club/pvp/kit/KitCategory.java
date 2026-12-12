package club.pvp.kit;

import java.util.Locale;

public enum KitCategory {

    NORMAL,
    SUBTIERS;

    public String display() {
        return this == SUBTIERS ? "SubTiers" : "Normal";
    }

    public static KitCategory parse(String s) {
        if (s == null) {
            return null;
        }
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "normal" -> NORMAL;
            case "subtiers", "sub" -> SUBTIERS;
            default -> null;
        };
    }
}
