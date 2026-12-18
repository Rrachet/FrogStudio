package studio.frog.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import studio.frog.config.FrogProperties;
import studio.frog.domain.Enums.LeadSource;
import studio.frog.domain.Lead;
import studio.frog.repo.LeadRepository;
import studio.frog.security.RateLimiter;
import studio.frog.service.NotificationService;

/** The website's "Start a project" form. Same payload as the original Node/Netlify endpoint. */
@RestController
public class ContactController {
    private final LeadRepository leads;
    private final NotificationService notify;
    private final RateLimiter limiter;
    private final FrogProperties props;
    private final ObjectMapper json;

    public ContactController(LeadRepository leads, NotificationService notify, RateLimiter limiter, FrogProperties props, ObjectMapper json) {
        this.leads = leads;
        this.notify = notify;
        this.limiter = limiter;
        this.props = props;
        this.json = json;
    }

    @PostMapping({"/api/contact", "/api/submit-form"})
    public Map<String, Object> submit(@RequestBody Map<String, Object> body, HttpServletRequest http) throws JsonProcessingException {
        limiter.check("lead", http, props.rateLimit().leadsPerHour(), Duration.ofHours(1));
        if (body.get("website_hp") != null && !String.valueOf(body.get("website_hp")).isBlank()) return Map.of("success", true); // honeypot
        String name = Views.clean(str(body.get("name")), 120);
        String email = Views.clean(str(body.get("email")), 254);
        if (name == null) throw ApiException.badRequest("Please tell us your name");
        if (!Views.isEmail(email)) throw ApiException.badRequest("Please enter a valid email address");

        List<String> services = new ArrayList<>();
        Object raw = body.get("services");
        if (raw instanceof Collection<?> c) c.forEach(s -> { String v = Views.clean(str(s), 80); if (v != null) services.add(v); });
        else if (raw != null) { String v = Views.clean(str(raw), 80); if (v != null) services.add(v); }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("industry", Views.clean(str(body.get("industry")), 120));
        details.put("city", Views.clean(str(body.get("city")), 120));
        details.put("services", services.stream().limit(20).toList());
        details.put("budget", Views.clean(str(body.get("budget")), 80));

        Lead l = new Lead();
        l.setSource(LeadSource.CONTACT_FORM);
        l.setName(name);
        l.setEmail(email);
        l.setPhone(Views.clean(str(body.get("phone")), 40));
        l.setCompany(Views.clean(str(Optional.ofNullable(body.get("brand")).orElse(body.get("company"))), 160));
        l.setMessage(Views.clean(str(Optional.ofNullable(body.get("objectives")).orElse(body.get("message"))), 4000));
        l.setDetailsJson(json.writeValueAsString(details));
        leads.save(l);

        Map<String, Object> row = new LinkedHashMap<>(details);
        row.put("source", "contact_form");
        row.put("name", name);
        row.put("email", email);
        row.put("phone", l.getPhone());
        row.put("brand", l.getCompany());
        row.put("objectives", l.getMessage());
        row.put("services", String.join(", ", services));
        row.put("timestamp", Instant.now().toString());
        notify.notifyTeam("New enquiry: " + name + (l.getCompany() == null ? "" : " (" + l.getCompany() + ")"),
                "Name: " + name + "\nEmail: " + email + "\nPhone: " + Objects.toString(l.getPhone(), "-") + "\nBrand: " + Objects.toString(l.getCompany(), "-")
                        + "\nServices: " + String.join(", ", services) + "\nBudget: " + Objects.toString(details.get("budget"), "-")
                        + "\n\n" + Objects.toString(l.getMessage(), ""), row);
        return Map.of("success", true, "message", "Thanks! We'll be in touch within one working day.");
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
}
