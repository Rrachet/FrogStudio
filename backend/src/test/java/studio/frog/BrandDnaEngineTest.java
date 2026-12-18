package studio.frog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import studio.frog.dna.*;

class BrandDnaEngineTest {
    private final BrandDnaEngine engine = new BrandDnaEngine();

    private BrandDnaInput input(Map<String, Integer> sliders, List<String> values) {
        return new BrandDnaInput("Acme", "Asha", "a@b.co", null, null, "Finance & Fintech", null, null, null, false,
                "We help small businesses close their books in three days with automated reconciliation.",
                "Finance teams at Indian SMEs", "The only tool built around GST workflows from day one", null, values, sliders);
    }

    @Test
    void ruler_profile_maps_to_ruler_and_scores_are_bounded() {
        var r = engine.run(input(Map.of("tradition", 10, "tone", 95, "reach", 95, "energy", 55, "stance", 95, "appeal", 30),
                List.of("Luxury", "Excellence", "Trust")), null);
        assertThat(r.primaryArchetype()).isEqualTo("ruler");
        assertThat(r.overallScore()).isBetween(0, 100);
        @SuppressWarnings("unchecked") var strands = (List<Map<String, Object>>) r.publicReport().get("strands");
        assertThat(strands).hasSize(6).allSatisfy(s -> assertThat((Integer) s.get("score")).isBetween(5, 98));
    }

    @Test
    void jester_profile_maps_to_jester() {
        var r = engine.run(input(Map.of("tradition", 75, "tone", 5, "reach", 15, "energy", 90, "stance", 10, "appeal", 85),
                List.of("Joy", "Community")), null);
        assertThat(r.primaryArchetype()).isEqualTo("jester");
    }

    @Test
    void is_deterministic_and_tolerates_missing_optional_fields() {
        var in = new BrandDnaInput("X", "Y", "a@b.co", null, null, "Other", null, null, null, false, "x", null, null, null, null, null);
        var a = engine.run(in, null);
        var b = engine.run(in, null);
        assertThat(a.publicReport()).isEqualTo(b.publicReport());
        assertThat(a.studioReport()).containsKeys("architecture", "positioningDraft", "roadmap");
    }

    @Test
    void public_report_never_contains_studio_draft() {
        var r = engine.run(input(Map.of(), List.of()), null);
        assertThat(r.publicReport()).doesNotContainKeys("architecture", "positioningDraft", "roadmap");
        assertThat(r.publicReport().get("locked").toString()).contains("Brand Architecture");
    }
}
