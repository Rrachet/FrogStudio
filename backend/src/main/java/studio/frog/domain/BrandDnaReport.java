package studio.frog.domain;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import studio.frog.domain.Enums.ReportStatus;

/**
 * A Brand DNA report. {@code publicJson} is what the visitor sees for free; {@code studioJson} is the
 * full engine output (architecture, positioning, roadmap drafts) that only the studio team can read.
 */
@Entity
@Table(name = "brand_dna_report")
public class BrandDnaReport {
    @Id private String id;
    @Column(name = "company_name", nullable = false) private String companyName;
    @Column(name = "contact_name", nullable = false) private String contactName;
    @Column(name = "contact_email", nullable = false) private String contactEmail;
    @Column(name = "contact_phone") private String contactPhone;
    private String website;
    @Column(nullable = false) private String industry;
    @Column(name = "inputs_json", nullable = false, columnDefinition = "TEXT") private String inputsJson;
    @Column(name = "public_json", nullable = false, columnDefinition = "TEXT") private String publicJson;
    @Column(name = "studio_json", nullable = false, columnDefinition = "TEXT") private String studioJson;
    @JdbcTypeCode(SqlTypes.VARBINARY) @Column(name = "logo_bytes") private byte[] logoBytes;
    @Column(name = "logo_type") private String logoType;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ReportStatus status = ReportStatus.FREE;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    @Column(name = "unlock_requested_at") private Instant unlockRequestedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String v) { companyName = v; }
    public String getContactName() { return contactName; }
    public void setContactName(String v) { contactName = v; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String v) { contactEmail = v; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String v) { contactPhone = v; }
    public String getWebsite() { return website; }
    public void setWebsite(String v) { website = v; }
    public String getIndustry() { return industry; }
    public void setIndustry(String v) { industry = v; }
    public String getInputsJson() { return inputsJson; }
    public void setInputsJson(String v) { inputsJson = v; }
    public String getPublicJson() { return publicJson; }
    public void setPublicJson(String v) { publicJson = v; }
    public String getStudioJson() { return studioJson; }
    public void setStudioJson(String v) { studioJson = v; }
    public byte[] getLogoBytes() { return logoBytes; }
    public void setLogoBytes(byte[] v) { logoBytes = v; }
    public String getLogoType() { return logoType; }
    public void setLogoType(String v) { logoType = v; }
    public ReportStatus getStatus() { return status; }
    public void setStatus(ReportStatus v) { status = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUnlockRequestedAt() { return unlockRequestedAt; }
    public void setUnlockRequestedAt(Instant v) { unlockRequestedAt = v; }
}
