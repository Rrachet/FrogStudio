package studio.frog.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import studio.frog.domain.*;
import studio.frog.domain.Enums.*;
import studio.frog.repo.*;
import studio.frog.security.CurrentUser;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final AppUserRepository users;
    private final LeadRepository leads;
    private final BrandDnaReportRepository reports;
    private final PasswordEncoder encoder;
    private final CurrentUser current;
    private final ObjectMapper json;

    public AdminController(AppUserRepository users, LeadRepository leads, BrandDnaReportRepository reports,
                           PasswordEncoder encoder, CurrentUser current, ObjectMapper json) {
        this.users = users;
        this.leads = leads;
        this.reports = reports;
        this.encoder = encoder;
        this.current = current;
        this.json = json;
    }

    @GetMapping("/overview")
    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);
        List<Lead> all = leads.findTop300ByOrderByCreatedAtDesc();
        List<BrandDnaReport> rs = reports.findTop200ByOrderByCreatedAtDesc();
        return Map.of(
                "clients", users.countByRole(Role.CLIENT),
                "analysts", users.countByRole(Role.ANALYST),
                "leadsThisWeek", all.stream().filter(l -> l.getCreatedAt().isAfter(weekAgo)).count(),
                "newLeads", all.stream().filter(l -> l.getStatus() == LeadStatus.NEW).count(),
                "reportsThisWeek", rs.stream().filter(r -> r.getCreatedAt().isAfter(weekAgo)).count(),
                "unlockRequests", rs.stream().filter(r -> r.getStatus() == ReportStatus.UNLOCK_REQUESTED).count());
    }

    // ------------------------------------------------------------------ users

    @GetMapping("/users")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUsers() {
        return users.findAllByOrderByRoleAscFullNameAsc().stream().map(Views::user).toList();
    }

    public record CreateUser(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 120) String name,
                             @NotNull Role role, @NotBlank @Size(min = 10, max = 200) String password,
                             @Size(max = 160) String company, @Size(max = 80) String industry, @Size(max = 300) String website, Long analystId) {}

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createUser(@Valid @RequestBody CreateUser r) {
        if (users.existsByEmailIgnoreCase(r.email().trim())) throw ApiException.conflict("An account with that email already exists");
        AppUser u = new AppUser();
        u.setEmail(r.email().trim().toLowerCase(Locale.ROOT));
        u.setFullName(Views.clean(r.name(), 120));
        u.setRole(r.role());
        u.setPasswordHash(encoder.encode(r.password()));
        u.setCompanyName(Views.clean(r.company(), 160));
        u.setIndustry(Views.clean(r.industry(), 80));
        u.setWebsite(Views.clean(r.website(), 300));
        if (r.role() == Role.CLIENT && r.analystId() != null) u.setAnalyst(analyst(r.analystId()));
        if (r.role() == Role.CLIENT && u.getCompanyName() == null) throw ApiException.badRequest("Clients need a company name");
        users.save(u);
        return Views.user(u);
    }

    public record UpdateUser(@Size(max = 120) String name, @Size(max = 160) String company, @Size(max = 80) String industry,
                             @Size(max = 300) String website, Long analystId, Boolean clearAnalyst, Boolean active,
                             @Size(min = 10, max = 200) String password) {}

    @PatchMapping("/users/{id}")
    @Transactional
    public Map<String, Object> updateUser(@PathVariable Long id, @Valid @RequestBody UpdateUser r, Authentication auth) {
        AppUser me = current.require(auth);
        AppUser u = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
        if (r.name() != null) u.setFullName(Views.clean(r.name(), 120));
        if (r.company() != null) u.setCompanyName(Views.clean(r.company(), 160));
        if (r.industry() != null) u.setIndustry(Views.clean(r.industry(), 80));
        if (r.website() != null) u.setWebsite(Views.clean(r.website(), 300));
        if (Boolean.TRUE.equals(r.clearAnalyst())) u.setAnalyst(null);
        else if (r.analystId() != null) {
            if (u.getRole() != Role.CLIENT) throw ApiException.badRequest("Only clients have an analyst");
            u.setAnalyst(analyst(r.analystId()));
        }
        if (r.active() != null) {
            if (u.getId().equals(me.getId()) && !r.active()) throw ApiException.badRequest("You can't deactivate your own account");
            u.setActive(r.active());
        }
        if (r.password() != null) u.setPasswordHash(encoder.encode(r.password()));
        return Views.user(u);
    }

    private AppUser analyst(Long id) {
        AppUser a = users.findById(id).orElseThrow(() -> ApiException.notFound("Analyst"));
        if (a.getRole() != Role.ANALYST && a.getRole() != Role.ADMIN) throw ApiException.badRequest("That user is not an analyst");
        return a;
    }

    // ------------------------------------------------------------------ leads

    @GetMapping("/leads")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listLeads() throws IOException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Lead l : leads.findTop300ByOrderByCreatedAtDesc()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("source", l.getSource().name());
            m.put("status", l.getStatus().name());
            m.put("name", l.getName());
            m.put("email", l.getEmail());
            m.put("phone", l.getPhone());
            m.put("company", l.getCompany());
            m.put("message", l.getMessage());
            m.put("details", l.getDetailsJson() == null ? null : json.readValue(l.getDetailsJson(), MAP));
            m.put("reportId", l.getReport() == null ? null : l.getReport().getId());
            m.put("createdAt", l.getCreatedAt().toString());
            out.add(m);
        }
        return out;
    }

    public record LeadStatusUpdate(@NotNull LeadStatus status) {}

    @PatchMapping("/leads/{id}")
    @Transactional
    public Map<String, Object> updateLead(@PathVariable Long id, @Valid @RequestBody LeadStatusUpdate r) {
        Lead l = leads.findById(id).orElseThrow(() -> ApiException.notFound("Lead"));
        l.setStatus(r.status());
        return Map.of("id", l.getId(), "status", l.getStatus().name());
    }

    // ------------------------------------------------------------------ Brand DNA reports

    @GetMapping("/brand-dna")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listReports() throws IOException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (BrandDnaReport r : reports.findTop200ByOrderByCreatedAtDesc()) {
            Map<String, Object> pub = json.readValue(r.getPublicJson(), MAP);
            Map<?, ?> overall = (Map<?, ?>) pub.get("overall");
            Map<?, ?> arch = (Map<?, ?>) ((Map<?, ?>) pub.get("archetype")).get("primary");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("company", r.getCompanyName());
            m.put("contact", r.getContactName());
            m.put("email", r.getContactEmail());
            m.put("industry", r.getIndustry());
            m.put("status", r.getStatus().name());
            m.put("score", overall.get("score"));
            m.put("archetype", arch.get("name"));
            m.put("createdAt", r.getCreatedAt().toString());
            out.add(m);
        }
        return out;
    }

    @GetMapping("/brand-dna/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> report(@PathVariable String id) throws IOException {
        BrandDnaReport r = reports.findById(id).orElseThrow(() -> ApiException.notFound("Report"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("status", r.getStatus().name());
        m.put("company", r.getCompanyName());
        m.put("contact", Map.of("name", r.getContactName(), "email", r.getContactEmail(), "phone", Objects.toString(r.getContactPhone(), "")));
        m.put("inputs", json.readValue(r.getInputsJson(), MAP));
        m.put("report", json.readValue(r.getPublicJson(), MAP));
        m.put("studio", json.readValue(r.getStudioJson(), MAP));
        m.put("logoUrl", r.getLogoBytes() == null ? null : "/api/brand-dna/" + r.getId() + "/logo");
        return m;
    }

    public record ReportStatusUpdate(@NotNull ReportStatus status) {}

    @PatchMapping("/brand-dna/{id}")
    @Transactional
    public Map<String, Object> setReportStatus(@PathVariable String id, @Valid @RequestBody ReportStatusUpdate r) {
        BrandDnaReport rep = reports.findById(id).orElseThrow(() -> ApiException.notFound("Report"));
        rep.setStatus(r.status());
        return Map.of("id", rep.getId(), "status", rep.getStatus().name());
    }
}
