package studio.frog.dna;

import java.util.List;

/** Palette and visual signals extracted from a logo. Shares sum to 1. */
public record LogoAnalysis(String mimeType, int width, int height, String background,
                           List<Swatch> palette, double colorfulness, double warmth,
                           double contrastRatio, String complexity, String shape) {

    public record Swatch(String hex, double share, double hue, double saturation, double lightness, String family) {
        public static Swatch of(String hex, double share) {
            int r = Integer.parseInt(hex.substring(1, 3), 16), g = Integer.parseInt(hex.substring(3, 5), 16), b = Integer.parseInt(hex.substring(5, 7), 16);
            double[] hsl = ColorMath.hsl(r, g, b);
            return new Swatch(hex, Math.round(share * 1000) / 1000.0, Math.round(hsl[0]), round2(hsl[1]), round2(hsl[2]), ColorMath.family(hsl));
        }
        public boolean chromatic() { return !ColorMath.NEUTRALS.contains(family); }
    }

    static LogoAnalysis of(String mime, int w, int h, String background, List<Swatch> palette, double edgeDensity) {
        double chroma = 0, warm = 0, cool = 0;
        for (Swatch s : palette) {
            if (s.chromatic()) chroma += s.share() * s.saturation();
            if (ColorMath.WARM.contains(s.family())) warm += s.share();
            if (ColorMath.COOL.contains(s.family())) cool += s.share();
        }
        double warmth = (warm + cool) == 0 ? 0 : (warm - cool) / (warm + cool); // -1 cool .. +1 warm
        double contrast = 1;
        for (Swatch a : palette)
            for (Swatch b : palette) contrast = Math.max(contrast, ColorMath.contrast(a.hex(), b.hex()));
        if (!"transparent".equals(background) && !"none".equals(background))
            for (Swatch a : palette) contrast = Math.max(contrast, ColorMath.contrast(a.hex(), background));
        long significant = palette.stream().filter(s -> s.share() >= 0.05).count();
        String complexity = significant <= 2 && edgeDensity < 0.12 ? "minimal" : significant <= 3 && edgeDensity < 0.22 ? "balanced" : "detailed";
        String shape = "unknown";
        if (w > 0 && h > 0) {
            double ar = (double) w / h;
            shape = ar >= 2.2 ? "horizontal wordmark" : ar >= 1.3 ? "landscape lockup" : ar >= 0.77 ? "compact mark" : "stacked lockup";
        }
        return new LogoAnalysis(mime, w, h, background, palette, round2(chroma), round2(warmth), round2(contrast), complexity, shape);
    }

    static double round2(double v) { return Math.round(v * 100) / 100.0; }
}
