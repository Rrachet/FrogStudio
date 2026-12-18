package studio.frog.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import studio.frog.domain.Enums.*;

/** A post, video, ad, campaign or marketing idea whose performance is tracked for a client. */
@Entity
@Table(name = "content_item")
public class ContentItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "client_id") private AppUser client;
    @Column(nullable = false) private String title;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Platform platform;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Format format;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ContentStatus status;
    private String url;
    @Column(name = "published_on") private LocalDate publishedOn;
    private String hypothesis;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Verdict verdict = Verdict.TESTING;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "created_by") private AppUser createdBy;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();

    @PreUpdate void touch() { updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public AppUser getClient() { return client; }
    public void setClient(AppUser client) { this.client = client; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Platform getPlatform() { return platform; }
    public void setPlatform(Platform platform) { this.platform = platform; }
    public Format getFormat() { return format; }
    public void setFormat(Format format) { this.format = format; }
    public ContentStatus getStatus() { return status; }
    public void setStatus(ContentStatus status) { this.status = status; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public LocalDate getPublishedOn() { return publishedOn; }
    public void setPublishedOn(LocalDate publishedOn) { this.publishedOn = publishedOn; }
    public String getHypothesis() { return hypothesis; }
    public void setHypothesis(String hypothesis) { this.hypothesis = hypothesis; }
    public Verdict getVerdict() { return verdict; }
    public void setVerdict(Verdict verdict) { this.verdict = verdict; }
    public AppUser getCreatedBy() { return createdBy; }
    public void setCreatedBy(AppUser createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
