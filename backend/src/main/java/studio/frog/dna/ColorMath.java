package studio.frog.dna;

import java.util.Set;

final class ColorMath {
    private ColorMath() {}

    static final Set<String> NEUTRALS = Set.of("black", "white", "grey");
    static final Set<String> WARM = Set.of("red", "orange", "yellow", "pink", "brown", "gold");
    static final Set<String> COOL = Set.of("blue", "teal", "green", "purple", "navy");

    static double[] hsl(int r, int g, int b) {
        double rf = r / 255.0, gf = g / 255.0, bf = b / 255.0;
        double max = Math.max(rf, Math.max(gf, bf)), min = Math.min(rf, Math.min(gf, bf));
        double l = (max + min) / 2, h = 0, s = 0;
        if (max != min) {
            double d = max - min;
            s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            if (max == rf) h = ((gf - bf) / d + (gf < bf ? 6 : 0));
            else if (max == gf) h = (bf - rf) / d + 2;
            else h = (rf - gf) / d + 4;
            h *= 60;
        }
        return new double[]{h, s, l};
    }

    static String family(double[] hsl) {
        double h = hsl[0], s = hsl[1], l = hsl[2];
        if (l < 0.12) return "black";
        if (l > 0.93) return "white";
        if (s < 0.14 || (s < 0.25 && (l < 0.2 || l > 0.85))) return "grey";
        if (h >= 20 && h < 50 && l < 0.38) return "brown";
        if (h >= 40 && h < 55 && s < 0.75 && l < 0.55) return "gold";
        if (h < 12 || h >= 345) return "red";
        if (h < 40) return "orange";
        if (h < 66) return "yellow";
        if (h < 160) return "green";
        if (h < 195) return "teal";
        if (h < 250) return l < 0.3 ? "navy" : "blue";
        if (h < 290) return "purple";
        return "pink";
    }

    static double luminance(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + i * 2, 3 + i * 2), 16) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    static double contrast(String a, String b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Hue-rotated companion colour, used to suggest an accent. */
    static String rotate(String hex, double degrees, double satBoost) {
        int r = Integer.parseInt(hex.substring(1, 3), 16), g = Integer.parseInt(hex.substring(3, 5), 16), b = Integer.parseInt(hex.substring(5, 7), 16);
        double[] hsl = hsl(r, g, b);
        double h = ((hsl[0] + degrees) % 360 + 360) % 360, s = Math.min(1, Math.max(0.35, hsl[1] + satBoost)), l = Math.min(0.62, Math.max(0.38, hsl[2]));
        double c = (1 - Math.abs(2 * l - 1)) * s, x = c * (1 - Math.abs((h / 60) % 2 - 1)), m = l - c / 2;
        double[] rgb = h < 60 ? new double[]{c, x, 0} : h < 120 ? new double[]{x, c, 0} : h < 180 ? new double[]{0, c, x}
                : h < 240 ? new double[]{0, x, c} : h < 300 ? new double[]{x, 0, c} : new double[]{c, 0, x};
        return String.format("#%02x%02x%02x", (int) Math.round((rgb[0] + m) * 255), (int) Math.round((rgb[1] + m) * 255), (int) Math.round((rgb[2] + m) * 255));
    }
}
