package studio.frog;

import static org.assertj.core.api.Assertions.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import studio.frog.dna.LogoAnalysis;
import studio.frog.dna.LogoAnalyzer;

class LogoAnalyzerTest {
    private final LogoAnalyzer analyzer = new LogoAnalyzer();

    @Test
    void extracts_palette_and_ignores_white_background() throws Exception {
        BufferedImage img = new BufferedImage(300, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, 300, 100);
        g.setColor(new Color(255, 144, 0)); g.fillRect(20, 20, 160, 60);
        g.setColor(new Color(20, 60, 200)); g.fillRect(200, 20, 80, 60);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);

        LogoAnalysis a = analyzer.analyze(out.toByteArray());
        assertThat(a.background()).isEqualTo("#ffffff");
        assertThat(a.palette()).extracting(LogoAnalysis.Swatch::family).containsExactly("orange", "blue");
        assertThat(a.palette().get(0).share()).isGreaterThan(0.6);
        assertThat(a.shape()).isEqualTo("horizontal wordmark");
    }

    @Test
    void reads_svg_colours_without_rendering() {
        String svg = "<svg viewBox=\"0 0 100 100\"><rect fill=\"#0a8\"/><path style=\"fill: rgb(255,0,0)\"/><script>alert(1)</script></svg>";
        LogoAnalysis a = analyzer.analyze(svg.getBytes(StandardCharsets.UTF_8));
        assertThat(a.mimeType()).isEqualTo("image/svg+xml");
        assertThat(a.palette()).extracting(LogoAnalysis.Swatch::hex).contains("#00aa88", "#ff0000");
    }

    @Test
    void rejects_non_images() {
        assertThatThrownBy(() -> analyzer.analyze("hello".getBytes())).isInstanceOf(LogoAnalyzer.LogoException.class);
        assertThatThrownBy(() -> analyzer.analyze("GIF89a-broken".getBytes())).isInstanceOf(LogoAnalyzer.LogoException.class);
    }
}
