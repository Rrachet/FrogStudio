package studio.frog.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import studio.frog.domain.*;
import studio.frog.domain.Enums.*;
import studio.frog.metrics.DashboardService;
import studio.frog.repo.*;
import studio.frog.security.CurrentUser;

/** The dedicated analyst's workspace: log content, record metrics, publish insights. Admins can use it too. */
@RestController
@RequestMapping("/api/analyst")
public class AnalystController {
    private final CurrentUser current;
    private final ContentAccess access;
    private final AppUserRepository users;
    private final ContentItemRepository content;
    private final MetricSnapshotRepository snapshots;
    private final AnalystNoteRepository notes;
    private final DashboardService dashboards;

    public AnalystController(CurrentUser current, ContentAccess access, AppUserRepository users, ContentItemRepository content,
                             MetricSnapshotRepository snapshots, AnalystNoteRepository notes, DashboardService dashboards) {
        this.current = current;
        this.access = access;
        this.users = users;
        this.content = content;
        this.snapshots = snapshots;
        this.notes = notes;
        this.dashboards = dashboards;
    }

    @GetMapping("/clients")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> clients(Authentication auth) {
        AppUser me = current.require(auth);
        List<AppUser> list = me.getRole() == Role.ADMIN ? users.findByRoleOrderByCompanyNameAsc(Role.CLIENT)
                : users.findByRoleAndAnalystIdOrderByCompanyNameAsc(Role.CLIENT, me.getId());
        return list.stream().map(Views::user).toList();
    }

    @GetMapping("/clients/{clientId}/dashboard")
    public Map<String, Object> dashboard(@PathVariable Long clientId, @RequestParam(defaultValue = "30") int days, Authentication auth) {
        AppUser client = access.clientFor(current.require(auth), clientId);
        LocalDate end = LocalDate.now();
        return dashboards.dashboard(client, end.minusDays(Range.clampDays(days) - 1), end);
    }

    public record ContentRequest(@NotBlank @Size(max = 200) String title, @NotNull Platform platform, @NotNull Format format,
                                 ContentStatus status, @Size(max = 500) String url, LocalDate publishedOn,
                                 @Size(max = 1000) String hypothesis, Verdict verdict) {}

    @PostMapping("/clients/{clientId}/content")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createContent(@PathVariable Long clientId, @Valid @RequestBody ContentRequest req, Authentication auth) {
        AppUser me = current.require(auth);
        AppUser client = access.clientFor(me, clientId);
        ContentItem c = new ContentItem();
        c.setClient(client);
        c.setCreatedBy(me);
        apply(c, req);
        content.save(c);
        return Map.of("id", c.getId());
    }

    @PutMapping("/content/{id}")
    @Transactional
    public Map<String, Object> updateContent(@PathVariable Long id, @Valid @RequestBody ContentRequest req, Authentication auth) {
        ContentItem c = access.contentFor(current.require(auth), id);
        apply(c, req);
        return Map.of("id", c.getId());
    }

    @DeleteMapping("/content/{id}")
    @Transactional
    public Map<String, Object> deleteContent(@PathVariable Long id, Authentication auth) {
        ContentItem c = access.contentFor(current.require(auth), id);
        snapshots.deleteByContentIdIn(List.of(c.getId()));
        content.delete(c);
        return Map.of("success", true);
    }

    private void apply(ContentItem c, ContentRequest r) {
        c.setTitle(Views.clean(r.title(), 200));
        c.setPlatform(r.platform());
        c.setFormat(r.format());
        c.setStatus(r.status() == null ? ContentStatus.LIVE : r.status());
        String url = Views.clean(r.url(), 500);
        if (url != null && !url.matches("(?i)^https?://\\S+$")) throw ApiException.badRequest("Links must start with http:// or https://");
        c.setUrl(url);
        c.setPublishedOn(r.publishedOn());
        c.setHypothesis(Views.clean(r.hypothesis(), 1000));
        c.setVerdict(r.verdict() == null ? Verdict.TESTING : r.verdict());
    }

    @GetMapping("/content/{id}/metrics")
    public List<Map<String, Object>> history(@PathVariable Long id, Authentication auth) {
        return access.history(current.require(auth), id);
    }

    public record SnapshotRequest(@NotNull LocalDate capturedOn,
                                  @PositiveOrZero Long impressions, @PositiveOrZero Long reach, @PositiveOrZero Long views,
                                  @PositiveOrZero Long likes, @PositiveOrZero Long comments, @PositiveOrZero Long shares,
                                  @PositiveOrZero Long saves, @PositiveOrZero Long clicks, @PositiveOrZero Long leads,
                                  @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal spend) {}

    /** Records lifetime-to-date numbers for a day. Posting the same day again overwrites it. */
    @PostMapping("/content/{id}/metrics")
    @Transactional
    public Map<String, Object> record(@PathVariable Long id, @Valid @RequestBody SnapshotRequest r, Authentication auth) {
        AppUser me = current.require(auth);
        ContentItem c = access.contentFor(me, id);
        if (r.capturedOn().isAfter(LocalDate.now().plusDays(1))) throw ApiException.badRequest("The date can't be in the future");
        MetricSnapshot s = snapshots.findByContentIdAndCapturedOn(c.getId(), r.capturedOn()).orElseGet(MetricSnapshot::new);
        s.setContent(c);
        s.setCapturedOn(r.capturedOn());
        s.setImpressions(n(r.impressions()));
        s.setReach(n(r.reach()));
        s.setViews(n(r.views()));
        s.setLikes(n(r.likes()));
        s.setComments(n(r.comments()));
        s.setShares(n(r.shares()));
        s.setSaves(n(r.saves()));
        s.setClicks(n(r.clicks()));
        s.setLeads(n(r.leads()));
        s.setSpend(r.spend() == null ? BigDecimal.ZERO : r.spend());
        s.setRecordedBy(me);
        snapshots.save(s);
        if (c.getStatus() == ContentStatus.PLANNED || c.getStatus() == ContentStatus.IDEA) c.setStatus(ContentStatus.LIVE);
        return ContentAccess.snapshotView(s);
    }

    @DeleteMapping("/metrics/{snapshotId}")
    @Transactional
    public Map<String, Object> deleteSnapshot(@PathVariable Long snapshotId, Authentication auth) {
        MetricSnapshot s = snapshots.findById(snapshotId).orElseThrow(() -> ApiException.notFound("Entry"));
        access.contentFor(current.require(auth), s.getContent().getId());
        snapshots.delete(s);
        return Map.of("success", true);
    }

    public record NoteRequest(@NotNull NoteKind kind, @NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 8000) String body) {}

    @PostMapping("/clients/{clientId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> addNote(@PathVariable Long clientId, @Valid @RequestBody NoteRequest r, Authentication auth) {
        AppUser me = current.require(auth);
        AnalystNote n = new AnalystNote();
        n.setClient(access.clientFor(me, clientId));
        n.setAuthor(me);
        n.setKind(r.kind());
        n.setTitle(Views.clean(r.title(), 200));
        n.setBody(Views.clean(r.body(), 8000));
        notes.save(n);
        return DashboardService.noteView(n);
    }

    @DeleteMapping("/notes/{id}")
    @Transactional
    public Map<String, Object> deleteNote(@PathVariable Long id, Authentication auth) {
        AppUser me = current.require(auth);
        AnalystNote n = notes.findById(id).orElseThrow(() -> ApiException.notFound("Note"));
        access.clientFor(me, n.getClient().getId());
        notes.delete(n);
        return Map.of("success", true);
    }

    private static long n(Long v) { return v == null ? 0 : v; }
}
