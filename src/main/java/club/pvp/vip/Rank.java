package club.pvp.vip;

import java.util.Locale;

public enum Rank {
    NONE("None"),
    VIP("VIP"),
    TESTER("TESTER");

    private final String display;

    Rank(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }

    public boolean isPaid() {
        return this != NONE;
    }

    public static Rank parse(String s) {
        if (s == null) {
            return null;
        }
        switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "vip":
                return VIP;
            case "tester":
                return TESTER;
            case "none", "remove", "unvip":
                return NONE;
            default:
                return null;
        }
    }
}
