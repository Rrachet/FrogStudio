package studio.frog.dna;

import java.util.List;
import java.util.Map;

public record BrandDnaInput(
        String companyName, String contactName, String email, String phone, String website,
        String industry, String stage, String goal, String portfolio, boolean separateAudiences,
        String description, String audience, String differentiator, String competitors,
        List<String> values, Map<String, Integer> sliders) {

    public int slider(String key) {
        Integer v = sliders == null ? null : sliders.get(key);
        return v == null ? 50 : Math.max(0, Math.min(100, v));
    }
}
