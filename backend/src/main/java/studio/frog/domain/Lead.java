package studio.frog.domain;

import jakarta.persistence.*;
import java.time.Instant;
import studio.frog.domain.Enums.*;

@Entity
@Table(name = "lead")
public class Lead {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private LeadSource source;
    @Column(nullable = false) private String name;
    @Column(nullable = false) private String email;
    private String phone;
    private String company;
    @Column(columnDefinition = "TEXT") private String message;
    @Column(name = "details_json", columnDefinition = "TEXT") private String detailsJson;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "report_id") private BrandDnaReport report;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private LeadStatus status = LeadStatus.NEW;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public LeadSource getSource() { return source; }
    public void setSource(LeadSource v) { source = v; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public String getEmail() { return email; }
    public void setEmail(String v) { email = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v; }
    public String getCompany() { return company; }
    public void setCompany(String v) { company = v; }
    public String getMessage() { return message; }
    public void setMessage(String v) { message = v; }
    public String getDetailsJson() { return detailsJson; }
    public void setDetailsJson(String v) { detailsJson = v; }
    public BrandDnaReport getReport() { return report; }
    public void setReport(BrandDnaReport v) { report = v; }
    public LeadStatus getStatus() { return status; }
    public void setStatus(LeadStatus v) { status = v; }
    public Instant getCreatedAt() { return createdAt; }
}
