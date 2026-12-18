package studio.frog.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import studio.frog.config.FrogProperties;
import studio.frog.dna.*;
import studio.frog.domain.BrandDnaReport;
import studio.frog.domain.Enums.LeadSource;
import studio.frog.domain.Enums.ReportStatus;
import studio.frog.domain.Lead;
import studio.frog.repo.BrandDnaReportRepository;
import studio.frog.repo.LeadRepository;
import studio.frog.security.RateLimiter;
import studio.frog.service.NotificationService;

@RestController
@RequestMapping("/api/brand-dna")
public class BrandDnaController {
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final BrandDnaEngine engine;
    private final LogoAnalyzer analyzer;
    private final BrandDnaReportRepository reports;
    private final LeadRepository leads;
    private final NotificationService notify;
    private final RateLimiter limiter;
    private final FrogProperties props;
    private final ObjectMapper json;

    public BrandDnaController(BrandDnaEngine engine, LogoAnalyzer analyzer, BrandDnaReportRepository reports, LeadRepository leads,
                              NotificationService notify, RateLimiter limiter, FrogProperties props, ObjectMapper json) {
        this.engine = engine;
        this.analyzer = analyzer;
        this.reports = reports;
        this.leads = leads;
        this.notify = notify;
        this.limiter = limiter;
        this.props = props;
        this.json = json;
    }

    /** Everything the form needs to render its choices. */
    @GetMapping("/options")
    public Map<String, Object> options() {
        return Map.of(
                "industries", DnaCatalog.INDUSTRIES.stream().map(DnaCatalog.Industry::name).toList(),
                "values", DnaCatalog.VALUES,
                "goals", DnaCatalog.GOALS,
                "stages", DnaCatalog.STAGES,
                "portfolio", DnaCatalog.PORTFOLIO,
                "axes", DnaCatalog.AXES.stream().map(a -> Map.of("key", a.key(), "left", a.left(), "right", a.right())).toList());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String, Object> create(@RequestParam Map<String, String> form,
                                      @RequestParam(value = "values", required = false) List<String> values,
                                      @RequestPart(value = "logo", required = false) MultipartFile logo,
                                      HttpServletRequest http) throws IOException {
        if (form.get("website_hp") != null && !form.get("website_hp").isBlank()) throw ApiException.badRequest("Invalid request");
        limiter.check("dna", http, props.rateLimit().brandDnaPerHour(), Duration.ofHours(1));

        String company = req(form, "companyName", 160, "Company name");
        String contact = req(form, "contactName", 120, "Your name");
        String email = req(form, "email", 254, "Email");
        if (!Views.isEmail(email)) throw ApiException.badRequest("Please enter a valid email address");
        String industry = req(form, "industry", 80, "Industry");
        if (DnaCatalog.INDUSTRIES.stream().noneMatch(i -> i.name().equals(industry))) throw ApiException.badRequest("Please pick an industry from the list");
        String description = req(form, "description", 1500, "What your company does");
        if (!"on".equals(form.get("consent")) && !"true".equals(form.get("consent")))
            throw ApiException.badRequest("Please accept the Terms and Privacy Policy to get your report");

        List<String> cleanValues = values == null ? List.of() : values.stream().filter(DnaCatalog.VALUES::contains).distinct().limit(3).toList();
        Map<String, Integer> sliders = new LinkedHashMap<>();
        for (DnaCatalog.Axis a : DnaCatalog.AXES) {
            String v = form.get(a.key());
            try { sliders.put(a.key(), v == null ? 50 : Math.max(0, Math.min(100, Integer.parseInt(v.trim())))); }
            catch (NumberFormatException e) { sliders.put(a.key(), 50); }
        }
        BrandDnaInput in = new BrandDnaInput(company, contact, email, Views.clean(form.get("phone"), 40), cleanUrl(form.get("website")),
                industry, oneOf(form.get("stage"), DnaCatalog.STAGES), oneOf(form.get("goal"), DnaCatalog.GOALS),
                oneOf(form.get("portfolio"), DnaCatalog.PORTFOLIO), "yes".equals(form.get("separateAudiences")),
                description, Views.clean(form.get("audience"), 600), Views.clean(form.get("differentiator"), 800),
                Views.clean(form.get("competitors"), 600), cleanValues, sliders);

        LogoAnalysis analysis = null;
        byte[] logoBytes = null;
        String logoType = null;
        if (logo != null && !logo.isEmpty()) {
            logoBytes = logo.getBytes();
            try {
                analysis = analyzer.analyze(logoBytes);
            } catch (LogoAnalyzer.LogoException e) {
                throw ApiException.badRequest(e.getMessage());
            }
            logoType = analysis.mimeType();
        }

        BrandDnaEngine.Result result = engine.run(in, analysis);

        BrandDnaReport r = new BrandDnaReport();
        r.setId(UUID.randomUUID().toString());
        r.setCompanyName(company);
        r.setContactName(contact);
        r.setContactEmail(email);
        r.setContactPhone(in.phone());
        r.setWebsite(in.website());
        r.setIndustry(industry);
        r.setInputsJson(json.writeValueAsString(in));
        r.setPublicJson(json.writeValueAsString(result.publicReport()));
        r.setStudioJson(json.writeValueAsString(result.studioReport()));
        r.setLogoBytes(logoBytes);
        r.setLogoType(logoType);
        reports.save(r);

        Lead lead = new Lead();
        lead.setSource(LeadSource.BRAND_DNA);
        lead.setName(contact);
        lead.setEmail(email);
        lead.setPhone(in.phone());
        lead.setCompany(company);
        lead.setMessage("Generated a free Brand DNA report (score " + result.overallScore() + ", " + result.primaryArchetype() + ").");
        lead.setReport(r);
        leads.save(lead);

        notify.notifyTeam("New Brand DNA report: " + company,
                contact + " <" + email + "> generated a Brand DNA report for " + company + " (" + industry + ").\nScore: "
                        + result.overallScore() + "\nArchetype: " + result.primaryArchetype() + "\nReport id: " + r.getId(),
                Map.of("source", "brand_dna", "name", contact, "email", email, "brand", company, "industry", industry,
                        "score", result.overallScore(), "timestamp", Instant.now().toString()));
        return view(r);
    }

    /** Reports are addressed by an unguessable id, which the visitor gets back when they create one. */
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> get(@PathVariable String id) throws IOException {
        return view(find(id));
    }

    @GetMapping("/{id}/logo")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> logo(@PathVariable String id) {
        BrandDnaReport r = find(id);
        if (r.getLogoBytes() == null) throw ApiException.notFound("Logo");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(r.getLogoType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate())
                // SVGs are user-supplied markup: never let them run scripts if opened directly.
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox")
                .header("X-Content-Type-Options", "nosniff")
                .body(r.getLogoBytes());
    }

    public record UnlockRequest(String name, String email, String phone, String message, String preferredContact) {}

    @PostMapping("/{id}/unlock")
    @Transactional
    public Map<String, Object> unlock(@PathVariable String id, @RequestBody UnlockRequest body, HttpServletRequest http) throws IOException {
        limiter.check("lead", http, props.rateLimit().leadsPerHour(), Duration.ofHours(1));
        BrandDnaReport r = find(id);
        String name = Optional.ofNullable(Views.clean(body.name(), 120)).orElse(r.getContactName());
        String email = Optional.ofNullable(Views.clean(body.email(), 254)).orElse(r.getContactEmail());
        if (!Views.isEmail(email)) throw ApiException.badRequest("Please enter a valid email address");

        Lead lead = new Lead();
        lead.setSource(LeadSource.BRAND_DNA_UNLOCK);
        lead.setName(name);
        lead.setEmail(email);
        lead.setPhone(Optional.ofNullable(Views.clean(body.phone(), 40)).orElse(r.getContactPhone()));
        lead.setCompany(r.getCompanyName());
        lead.setMessage(Views.clean(body.message(), 2000));
        lead.setDetailsJson(json.writeValueAsString(Map.of("preferredContact", Objects.toString(Views.clean(body.preferredContact(), 40), "email"))));
        lead.setReport(r);
        leads.save(lead);
        if (r.getStatus() == ReportStatus.FREE) r.setStatus(ReportStatus.UNLOCK_REQUESTED);
        r.setUnlockRequestedAt(Instant.now());

        notify.notifyTeam("Brand DNA proposal requested: " + r.getCompanyName(),
                name + " <" + email + "> wants the full Brand Architecture and Brand DNA proposal for " + r.getCompanyName()
                        + ".\nPhone: " + Objects.toString(lead.getPhone(), "-") + "\nPreferred contact: " + Objects.toString(body.preferredContact(), "email")
                        + "\n\n" + Objects.toString(lead.getMessage(), "") + "\n\nReport id: " + r.getId(),
                Map.of("source", "brand_dna_unlock", "name", name, "email", email, "brand", r.getCompanyName(), "timestamp", Instant.now().toString()));
        return Map.of("success", true, "status", r.getStatus().name(),
                "message", "Request received. A Frog Studios strategist will reach out within one working day.");
    }

    // ------------------------------------------------------------------

    private Map<String, Object> view(BrandDnaReport r) throws IOException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("status", r.getStatus().name());
        m.put("createdAt", r.getCreatedAt().toString());
        m.put("logoUrl", r.getLogoBytes() == null ? null : "/api/brand-dna/" + r.getId() + "/logo");
        m.put("report", json.readValue(r.getPublicJson(), MAP));
        // Once the studio has unlocked a report, the visitor sees the full strategy draft too.
        if (r.getStatus() == ReportStatus.UNLOCKED) m.put("full", json.readValue(r.getStudioJson(), MAP));
        return m;
    }

    private BrandDnaReport find(String id) {
        if (id == null || !id.matches("[0-9a-fA-F-]{36}")) throw ApiException.notFound("Report");
        return reports.findById(id).orElseThrow(() -> ApiException.notFound("Report"));
    }

    private static String req(Map<String, String> form, String key, int max, String label) {
        String v = Views.clean(form.get(key), max);
        if (v == null) throw ApiException.badRequest(label + " is required");
        return v;
    }

    private static String oneOf(String v, List<String> allowed) {
        return v != null && allowed.contains(v) ? v : null;
    }

    private static String cleanUrl(String v) {
        String s = Views.clean(v, 300);
        if (s == null) return null;
        if (!s.matches("(?i)^(https?://)?[\\w.-]+\\.[a-z]{2,}(/\\S*)?$")) return null;
        return s.toLowerCase(Locale.ROOT).startsWith("http") ? s : "https://" + s;
    }
}
