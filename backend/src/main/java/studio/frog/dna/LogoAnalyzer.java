package studio.frog.dna;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Pulls a brand palette and a few visual signals out of a logo: PNG, JPG, GIF, WebP (decoded) or
 * SVG (fill/stroke colours are read from the markup; the SVG is never rendered or executed).
 */
@Component
public class LogoAnalyzer {

    public static final int MAX_DIMENSION = 6000;
    private static final int SAMPLE = 96;
    private static final int K = 6;

    public LogoAnalysis analyze(byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new LogoException("The logo file is empty");
        String type = sniffType(bytes);
        return switch (type) {
            case "image/svg+xml" -> analyzeSvg(new String(bytes, StandardCharsets.UTF_8));
            case "image/png", "image/jpeg", "image/gif", "image/webp" -> analyzeRaster(bytes, type);
            default -> throw new LogoException("Please upload a PNG, JPG, WebP or SVG logo");
        };
    }

    /** Decide the type from the file's bytes, never from the name or the browser's claim. */
    public static String sniffType(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F') return "image/gif";
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        String head = new String(b, 0, Math.min(b.length, 2048), StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        if (head.contains("<svg")) return "image/svg+xml";
        return "unknown";
    }

    // ---------------------------------------------------------------- raster

    private LogoAnalysis analyzeRaster(byte[] bytes, String type) {
        BufferedImage img;
        int w, h;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new LogoException("We couldn't read that image. Try a PNG or JPG.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                w = reader.getWidth(0);
                h = reader.getHeight(0);
                if (w > MAX_DIMENSION || h > MAX_DIMENSION) throw new LogoException("That image is too large. Keep it under 6000 px per side.");
                img = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new LogoException("We couldn't read that image. Try a PNG or JPG.");
        }

        // Downsample with a fixed grid.
        double scale = Math.min(1.0, (double) SAMPLE / Math.max(w, h));
        int sw = Math.max(1, (int) Math.round(w * scale)), sh = Math.max(1, (int) Math.round(h * scale));
        int[][] argb = new int[sh][sw];
        for (int y = 0; y < sh; y++)
            for (int x = 0; x < sw; x++)
                argb[y][x] = img.getRGB(Math.min(w - 1, (int) (x / scale)), Math.min(h - 1, (int) (y / scale)));

        boolean transparentBg = false;
        int opaque = 0, total = sw * sh;
        for (int[] row : argb) for (int p : row) if ((p >>> 24) >= 128) opaque++;
        if (opaque < total * 0.92) transparentBg = true;

        // Detect a solid background colour from the border.
        double[] bg = null;
        if (!transparentBg) {
            List<double[]> border = new ArrayList<>();
            for (int x = 0; x < sw; x++) { border.add(rgb(argb[0][x])); border.add(rgb(argb[sh - 1][x])); }
            for (int y = 0; y < sh; y++) { border.add(rgb(argb[y][0])); border.add(rgb(argb[y][sw - 1])); }
            double[] mean = mean(border);
            long near = border.stream().filter(c -> dist(c, mean) < 30).count();
            if (near >= border.size() * 0.6) bg = mean;
        }

        List<double[]> px = new ArrayList<>();
        for (int[] row : argb) for (int p : row) {
            if ((p >>> 24) < 128) continue;
            double[] c = rgb(p);
            if (bg != null && dist(c, bg) < 28) continue;
            px.add(c);
        }
        boolean bgDropped = bg != null;
        if (px.size() < Math.max(12, total * 0.02)) { // the "logo" is basically the background colour
            px.clear();
            for (int[] row : argb) for (int p : row) if ((p >>> 24) >= 128) px.add(rgb(p));
            bgDropped = false;
        }
        if (px.isEmpty()) throw new LogoException("That image looks empty");

        List<LogoAnalysis.Swatch> palette = kmeans(px);
        String background = transparentBg ? "transparent" : bgDropped ? hex(bg) : "none";
        double edgeDensity = edgeDensity(argb);
        return LogoAnalysis.of(type, w, h, background, palette, edgeDensity);
    }

    private static double edgeDensity(int[][] a) {
        int edges = 0, n = 0;
        for (int y = 0; y < a.length - 1; y++)
            for (int x = 0; x < a[0].length - 1; x++) {
                double[] c = rgb(a[y][x]);
                if (dist(c, rgb(a[y][x + 1])) > 60 || dist(c, rgb(a[y + 1][x])) > 60) edges++;
                n++;
            }
        return n == 0 ? 0 : (double) edges / n;
    }

    private List<LogoAnalysis.Swatch> kmeans(List<double[]> px) {
        Random rnd = new Random(42);
        int k = Math.min(K, px.size());
        List<double[]> centers = new ArrayList<>();
        centers.add(px.get(rnd.nextInt(px.size())).clone());
        while (centers.size() < k) { // k-means++ seeding
            double[] d2 = new double[px.size()];
            double sum = 0;
            for (int i = 0; i < px.size(); i++) {
                double best = Double.MAX_VALUE;
                for (double[] c : centers) best = Math.min(best, sq(px.get(i), c));
                d2[i] = best;
                sum += best;
            }
            if (sum == 0) break;
            double r = rnd.nextDouble() * sum;
            int idx = 0;
            for (; idx < d2.length - 1; idx++) { r -= d2[idx]; if (r <= 0) break; }
            centers.add(px.get(idx).clone());
        }
        int[] assign = new int[px.size()];
        for (int iter = 0; iter < 15; iter++) {
            double[][] acc = new double[centers.size()][4];
            for (int i = 0; i < px.size(); i++) {
                int best = 0; double bd = Double.MAX_VALUE;
                for (int c = 0; c < centers.size(); c++) { double d = sq(px.get(i), centers.get(c)); if (d < bd) { bd = d; best = c; } }
                assign[i] = best;
                double[] p = px.get(i);
                acc[best][0] += p[0]; acc[best][1] += p[1]; acc[best][2] += p[2]; acc[best][3]++;
            }
            for (int c = 0; c < centers.size(); c++)
                if (acc[c][3] > 0) centers.set(c, new double[]{acc[c][0] / acc[c][3], acc[c][1] / acc[c][3], acc[c][2] / acc[c][3]});
        }
        int[] counts = new int[centers.size()];
        for (int a : assign) counts[a]++;
        // Merge near-identical clusters.
        List<double[]> merged = new ArrayList<>();
        List<Integer> mergedCounts = new ArrayList<>();
        for (int c = 0; c < centers.size(); c++) {
            if (counts[c] == 0) continue;
            boolean done = false;
            for (int m = 0; m < merged.size(); m++) {
                if (dist(merged.get(m), centers.get(c)) < 24) {
                    int a = mergedCounts.get(m), b = counts[c];
                    double[] x = merged.get(m), y = centers.get(c);
                    merged.set(m, new double[]{(x[0] * a + y[0] * b) / (a + b), (x[1] * a + y[1] * b) / (a + b), (x[2] * a + y[2] * b) / (a + b)});
                    mergedCounts.set(m, a + b);
                    done = true;
                    break;
                }
            }
            if (!done) { merged.add(centers.get(c)); mergedCounts.add(counts[c]); }
        }
        List<LogoAnalysis.Swatch> out = new ArrayList<>();
        for (int i = 0; i < merged.size(); i++) {
            double share = (double) mergedCounts.get(i) / px.size();
            if (share >= 0.03) out.add(LogoAnalysis.Swatch.of(hex(merged.get(i)), share));
        }
        return normalize(out);
    }

    // ---------------------------------------------------------------- svg

    private static final Pattern SVG_COLOR = Pattern.compile(
            "(?:fill|stroke|stop-color|color)\\s*[:=]\\s*[\"']?\\s*(#[0-9a-fA-F]{6}\\b|#[0-9a-fA-F]{3}\\b|rgba?\\([^)]*\\))");
    private static final Pattern SVG_DIMS = Pattern.compile("viewBox\\s*=\\s*[\"']\\s*[-\\d.]+[ ,]+[-\\d.]+[ ,]+([\\d.]+)[ ,]+([\\d.]+)");

    private LogoAnalysis analyzeSvg(String svg) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Matcher m = SVG_COLOR.matcher(svg);
        while (m.find()) {
            String hex = parseCssColor(m.group(1));
            if (hex != null) counts.merge(hex, 1, Integer::sum);
        }
        if (counts.isEmpty()) counts.put("#000000", 1); // SVG default fill is black
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        List<LogoAnalysis.Swatch> palette = new ArrayList<>();
        counts.forEach((hex, n) -> palette.add(LogoAnalysis.Swatch.of(hex, (double) n / total)));
        palette.sort(Comparator.comparingDouble(LogoAnalysis.Swatch::share).reversed());
        int w = 0, h = 0;
        Matcher d = SVG_DIMS.matcher(svg);
        if (d.find()) {
            try { w = (int) Double.parseDouble(d.group(1)); h = (int) Double.parseDouble(d.group(2)); } catch (NumberFormatException ignored) { }
        }
        return LogoAnalysis.of("image/svg+xml", w, h, "transparent",
                normalize(new ArrayList<>(palette.subList(0, Math.min(6, palette.size())))), Math.min(0.3, 0.04 * counts.size()));
    }

    static String parseCssColor(String v) {
        v = v.trim().toLowerCase(Locale.ROOT);
        if (v.startsWith("#") && v.length() == 4)
            return "#" + v.charAt(1) + v.charAt(1) + v.charAt(2) + v.charAt(2) + v.charAt(3) + v.charAt(3);
        if (v.startsWith("#") && v.length() == 7) return v;
        if (v.startsWith("rgb")) {
            String[] parts = v.substring(v.indexOf('(') + 1, v.indexOf(')')).split("[,\\s/]+");
            if (parts.length < 3) return null;
            try {
                if (parts.length >= 4 && Double.parseDouble(parts[3].replace("%", "")) == 0) return null;
                int r = clamp((int) Double.parseDouble(parts[0])), g = clamp((int) Double.parseDouble(parts[1])), b = clamp((int) Double.parseDouble(parts[2]));
                return String.format("#%02x%02x%02x", r, g, b);
            } catch (NumberFormatException e) { return null; }
        }
        return null;
    }

    // ---------------------------------------------------------------- helpers

    private static List<LogoAnalysis.Swatch> normalize(List<LogoAnalysis.Swatch> in) {
        in.sort(Comparator.comparingDouble(LogoAnalysis.Swatch::share).reversed());
        List<LogoAnalysis.Swatch> top = new ArrayList<>(in.subList(0, Math.min(5, in.size())));
        double sum = top.stream().mapToDouble(LogoAnalysis.Swatch::share).sum();
        List<LogoAnalysis.Swatch> out = new ArrayList<>();
        for (LogoAnalysis.Swatch s : top) out.add(LogoAnalysis.Swatch.of(s.hex(), sum == 0 ? 0 : s.share() / sum));
        return out;
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    static double[] rgb(int p) { return new double[]{(p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF}; }
    private static double sq(double[] a, double[] b) { double r = a[0] - b[0], g = a[1] - b[1], bl = a[2] - b[2]; return r * r + g * g + bl * bl; }
    static double dist(double[] a, double[] b) { return Math.sqrt(sq(a, b)); }
    private static double[] mean(List<double[]> l) {
        double[] m = new double[3];
        for (double[] c : l) { m[0] += c[0]; m[1] += c[1]; m[2] += c[2]; }
        return new double[]{m[0] / l.size(), m[1] / l.size(), m[2] / l.size()};
    }
    static String hex(double[] c) { return String.format("#%02x%02x%02x", clamp((int) Math.round(c[0])), clamp((int) Math.round(c[1])), clamp((int) Math.round(c[2]))); }

    public static class LogoException extends RuntimeException {
        public LogoException(String m) { super(m); }
    }
}
