package studio.frog.metrics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import studio.frog.domain.*;
import studio.frog.domain.Enums.Format;
import studio.frog.repo.*;

/**
 * Turns cumulative per-content snapshots into period numbers. A content item's value for a period is
 * its latest cumulative value at the period end minus its latest value before the period started.
 */
@Service
public class DashboardService {
    private final ContentItemRepository content;
    private final MetricSnapshotRepository snapshots;
    private final AnalystNoteRepository notes;
    private final AppUserRepository users;

    public DashboardService(ContentItemRepository content, MetricSnapshotRepository snapshots, AnalystNoteRepository notes, AppUserRepository users) {
        this.users = users;
        this.content = content;
        this.snapshots = snapshots;
        this.notes = notes;
    }

    /** Running totals for one content item. */
    record Totals(long impressions, long reach, long views, long engagements, long likes, long comments, long shares,
                  long saves, long clicks, long leads, BigDecimal spend) {
        static final Totals ZERO = new Totals(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BigDecimal.ZERO);

        static Totals of(MetricSnapshot s) {
            return new Totals(s.getImpressions(), s.getReach(), s.getViews(), s.engagements(), s.getLikes(), s.getComments(),
                    s.getShares(), s.getSaves(), s.getClicks(), s.getLeads(), s.getSpend());
        }

        Totals minus(Totals o) {
            return new Totals(pos(impressions - o.impressions), pos(reach - o.reach), pos(views - o.views), pos(engagements - o.engagements),
                    pos(likes - o.likes), pos(comments - o.comments), pos(shares - o.shares), pos(saves - o.saves),
                    pos(clicks - o.clicks), pos(leads - o.leads), spend.subtract(o.spend).max(BigDecimal.ZERO));
        }

        Totals plus(Totals o) {
            return new Totals(impressions + o.impressions, reach + o.reach, views + o.views, engagements + o.engagements,
                    likes + o.likes, comments + o.comments, shares + o.shares, saves + o.saves, clicks + o.clicks, leads + o.leads, spend.add(o.spend));
        }

        private static long pos(long v) { return Math.max(0, v); }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard(AppUser clientRef, LocalDate from, LocalDate to) {
        AppUser client = users.findById(clientRef.getId()).orElseThrow(); // reload inside this transaction
        if (to.isBefore(from)) throw new IllegalArgumentException("bad range");
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate prevFrom = from.minusDays(days);

        List<ContentItem> items = content.findByClientIdOrderByPublishedOnDescIdDesc(client.getId());
        Map<Long, List<MetricSnapshot>> byItem = snapshots.findForClientUntil(client.getId(), to).stream()
                .collect(Collectors.groupingBy(s -> s.getContent().getId(), LinkedHashMap::new, Collectors.toList()));

        Totals period = Totals.ZERO, previous = Totals.ZERO;
        Map<String, Totals> byPlatform = new TreeMap<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ContentItem c : items) {
            List<MetricSnapshot> list = byItem.getOrDefault(c.getId(), List.of());
            Totals atEnd = cumAt(list, to), beforeStart = cumAt(list, from.minusDays(1)), beforePrev = cumAt(list, prevFrom.minusDays(1));
            Totals p = atEnd.minus(beforeStart);
            period = period.plus(p);
            previous = previous.plus(beforeStart.minus(beforePrev));
            byPlatform.merge(c.getPlatform().name(), p, Totals::plus);
            rows.add(contentRow(c, p, atEnd, list.isEmpty() ? null : list.get(list.size() - 1).getCapturedOn()));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("client", Map.of("id", client.getId(), "company", Objects.requireNonNullElse(client.getCompanyName(), client.getFullName()),
                "industry", Objects.requireNonNullElse(client.getIndustry(), "")));
        AppUser analyst = client.getAnalyst();
        out.put("analyst", analyst == null ? null : Map.of("name", analyst.getFullName(), "email", analyst.getEmail()));
        out.put("range", Map.of("from", from.toString(), "to", to.toString(), "days", days));
        out.put("kpis", kpis(period, previous));
        out.put("series", series(items, byItem, from, to));
        out.put("platforms", byPlatform.entrySet().stream().filter(e -> e.getValue().reach() + e.getValue().views() + e.getValue().engagements() > 0)
                .map(e -> Map.<String, Object>of("platform", e.getKey(), "reach", e.getValue().reach(), "views", e.getValue().views(),
                        "engagements", e.getValue().engagements(), "leads", e.getValue().leads(),
                        "engagementRate", rate(e.getValue().engagements(), denom(e.getValue())))).toList());
        rows.sort(Comparator.comparingLong((Map<String, Object> r) -> ((Number) ((Map<?, ?>) r.get("period")).get("engagements")).longValue()).reversed());
        out.put("content", rows);
        out.put("ideas", rows.stream().filter(r -> r.get("hypothesis") != null || Format.IDEA.name().equals(r.get("format")) || Format.CAMPAIGN.name().equals(r.get("format"))).toList());
        out.put("verdicts", items.stream().collect(Collectors.groupingBy(i -> i.getVerdict().name(), TreeMap::new, Collectors.counting())));
        out.put("notes", notes.findTop50ByClientIdOrderByCreatedAtDesc(client.getId()).stream().limit(20).map(DashboardService::noteView).toList());
        return out;
    }

    public static Map<String, Object> noteView(AnalystNote n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("kind", n.getKind().name());
        m.put("title", n.getTitle());
        m.put("body", n.getBody());
        m.put("author", n.getAuthor().getFullName());
        m.put("createdAt", n.getCreatedAt().toString());
        return m;
    }

    private Map<String, Object> contentRow(ContentItem c, Totals period, Totals lifetime, LocalDate lastCaptured) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("title", c.getTitle());
        m.put("platform", c.getPlatform().name());
        m.put("format", c.getFormat().name());
        m.put("status", c.getStatus().name());
        m.put("verdict", c.getVerdict().name());
        m.put("url", c.getUrl());
        m.put("publishedOn", c.getPublishedOn() == null ? null : c.getPublishedOn().toString());
        m.put("hypothesis", c.getHypothesis());
        m.put("lastCaptured", lastCaptured == null ? null : lastCaptured.toString());
        m.put("period", totalsView(period));
        m.put("lifetime", totalsView(lifetime));
        return m;
    }

    private static Map<String, Object> totalsView(Totals t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("impressions", t.impressions());
        m.put("reach", t.reach());
        m.put("views", t.views());
        m.put("engagements", t.engagements());
        m.put("clicks", t.clicks());
        m.put("leads", t.leads());
        m.put("spend", t.spend());
        m.put("engagementRate", rate(t.engagements(), denom(t)));
        return m;
    }

    private List<Map<String, Object>> kpis(Totals p, Totals prev) {
        List<Map<String, Object>> k = new ArrayList<>();
        k.add(kpi("reach", "Reach", p.reach(), prev.reach(), "count"));
        k.add(kpi("views", "Video views", p.views(), prev.views(), "count"));
        k.add(kpi("engagements", "Engagements", p.engagements(), prev.engagements(), "count"));
        k.add(kpi("engagementRate", "Engagement rate", rate(p.engagements(), denom(p)), rate(prev.engagements(), denom(prev)), "percent"));
        k.add(kpi("clicks", "Clicks", p.clicks(), prev.clicks(), "count"));
        k.add(kpi("leads", "Leads", p.leads(), prev.leads(), "count"));
        k.add(kpi("spend", "Ad spend", p.spend().doubleValue(), prev.spend().doubleValue(), "currency"));
        double cpl = p.leads() == 0 ? 0 : p.spend().divide(BigDecimal.valueOf(p.leads()), 2, RoundingMode.HALF_UP).doubleValue();
        double prevCpl = prev.leads() == 0 ? 0 : prev.spend().divide(BigDecimal.valueOf(prev.leads()), 2, RoundingMode.HALF_UP).doubleValue();
        Map<String, Object> c = kpi("costPerLead", "Cost per lead", cpl, prevCpl, "currency");
        c.put("lowerIsBetter", true);
        k.add(c);
        return k;
    }

    private Map<String, Object> kpi(String key, String label, double value, double previous, String unit) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("value", value);
        m.put("previous", previous);
        m.put("change", previous == 0 ? null : Math.round((value - previous) / previous * 1000) / 10.0);
        m.put("unit", unit);
        return m;
    }

    /** Daily increments (weekly when the range is long), summed across all content. */
    private Map<String, Object> series(List<ContentItem> items, Map<Long, List<MetricSnapshot>> byItem, LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        int step = days > 120 ? 7 : 1;
        List<String> labels = new ArrayList<>();
        List<Long> reach = new ArrayList<>(), views = new ArrayList<>(), engagements = new ArrayList<>(), leads = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(step)) {
            LocalDate end = d.plusDays(step - 1).isAfter(to) ? to : d.plusDays(step - 1);
            Totals sum = Totals.ZERO;
            for (ContentItem c : items) {
                List<MetricSnapshot> list = byItem.getOrDefault(c.getId(), List.of());
                if (!list.isEmpty()) sum = sum.plus(cumAt(list, end).minus(cumAt(list, d.minusDays(1))));
            }
            labels.add(d.toString());
            reach.add(sum.reach());
            views.add(sum.views());
            engagements.add(sum.engagements());
            leads.add(sum.leads());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("granularity", step == 1 ? "day" : "week");
        m.put("labels", labels);
        m.put("reach", reach);
        m.put("views", views);
        m.put("engagements", engagements);
        m.put("leads", leads);
        return m;
    }

    /**
     * Cumulative totals as of {@code date}. Analysts record every few days, so between two snapshots the
     * value is linearly interpolated; after the last snapshot it holds; before the first it is zero.
     */
    static Totals cumAt(List<MetricSnapshot> sorted, LocalDate date) {
        int lo = 0, hi = sorted.size() - 1, found = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (!sorted.get(mid).getCapturedOn().isAfter(date)) { found = mid; lo = mid + 1; } else hi = mid - 1;
        }
        if (found < 0) return Totals.ZERO;
        MetricSnapshot a = sorted.get(found);
        if (a.getCapturedOn().equals(date) || found == sorted.size() - 1) return Totals.of(a);
        MetricSnapshot b = sorted.get(found + 1);
        double f = (double) ChronoUnit.DAYS.between(a.getCapturedOn(), date) / ChronoUnit.DAYS.between(a.getCapturedOn(), b.getCapturedOn());
        Totals x = Totals.of(a), y = Totals.of(b);
        return new Totals(lerp(x.impressions(), y.impressions(), f), lerp(x.reach(), y.reach(), f), lerp(x.views(), y.views(), f),
                lerp(x.engagements(), y.engagements(), f), lerp(x.likes(), y.likes(), f), lerp(x.comments(), y.comments(), f),
                lerp(x.shares(), y.shares(), f), lerp(x.saves(), y.saves(), f), lerp(x.clicks(), y.clicks(), f), lerp(x.leads(), y.leads(), f),
                x.spend().add(y.spend().subtract(x.spend()).multiply(BigDecimal.valueOf(f))).setScale(2, RoundingMode.HALF_UP));
    }

    private static long lerp(long a, long b, double f) { return Math.round(a + (b - a) * f); }

    private static long denom(Totals t) { return t.reach() > 0 ? t.reach() : t.impressions() > 0 ? t.impressions() : t.views(); }
    private static double rate(long num, long den) { return den == 0 ? 0 : Math.round((double) num / den * 10000) / 100.0; }
}
