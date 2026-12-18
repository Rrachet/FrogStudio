package studio.frog.web;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import studio.frog.metrics.DashboardService;
import studio.frog.security.CurrentUser;

@RestController
@RequestMapping("/api/client")
public class ClientController {
    private final CurrentUser current;
    private final DashboardService dashboards;
    private final ContentAccess access;

    public ClientController(CurrentUser current, DashboardService dashboards, ContentAccess access) {
        this.current = current;
        this.dashboards = dashboards;
        this.access = access;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(@RequestParam(defaultValue = "30") int days,
                                         @RequestParam(required = false) LocalDate to, Authentication auth) {
        LocalDate end = to == null ? LocalDate.now() : to;
        return dashboards.dashboard(current.require(auth), end.minusDays(Range.clampDays(days) - 1), end);
    }

    @GetMapping("/content/{id}/metrics")
    public Object contentMetrics(@PathVariable Long id, Authentication auth) {
        return access.history(current.require(auth), id);
    }
}
