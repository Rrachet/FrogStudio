package studio.frog.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import studio.frog.domain.MetricSnapshot;

class DashboardMathTest {
    private static MetricSnapshot snap(LocalDate d, long reach) {
        MetricSnapshot s = new MetricSnapshot();
        s.setCapturedOn(d);
        s.setReach(reach);
        return s;
    }

    @Test
    void cumulative_values_are_interpolated_between_snapshots() {
        LocalDate d0 = LocalDate.of(2026, 1, 1);
        List<MetricSnapshot> list = List.of(snap(d0, 100), snap(d0.plusDays(4), 500));
        assertThat(DashboardService.cumAt(list, d0.minusDays(1)).reach()).isZero();
        assertThat(DashboardService.cumAt(list, d0).reach()).isEqualTo(100);
        assertThat(DashboardService.cumAt(list, d0.plusDays(2)).reach()).isEqualTo(300);
        assertThat(DashboardService.cumAt(list, d0.plusDays(30)).reach()).isEqualTo(500);
    }
}
