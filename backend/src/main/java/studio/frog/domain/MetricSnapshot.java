package studio.frog.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Lifetime-to-date numbers for one content item as of {@code capturedOn}. One row per item per day. */
@Entity
@Table(name = "metric_snapshot")
public class MetricSnapshot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "content_id") private ContentItem content;
    @Column(name = "captured_on", nullable = false) private LocalDate capturedOn;
    private long impressions, reach, views, likes, comments, shares, saves, clicks, leads;
    @Column(nullable = false, precision = 14, scale = 2) private BigDecimal spend = BigDecimal.ZERO;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "recorded_by") private AppUser recordedBy;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    public long engagements() { return likes + comments + shares + saves; }

    public Long getId() { return id; }
    public ContentItem getContent() { return content; }
    public void setContent(ContentItem content) { this.content = content; }
    public LocalDate getCapturedOn() { return capturedOn; }
    public void setCapturedOn(LocalDate capturedOn) { this.capturedOn = capturedOn; }
    public long getImpressions() { return impressions; }
    public void setImpressions(long v) { impressions = v; }
    public long getReach() { return reach; }
    public void setReach(long v) { reach = v; }
    public long getViews() { return views; }
    public void setViews(long v) { views = v; }
    public long getLikes() { return likes; }
    public void setLikes(long v) { likes = v; }
    public long getComments() { return comments; }
    public void setComments(long v) { comments = v; }
    public long getShares() { return shares; }
    public void setShares(long v) { shares = v; }
    public long getSaves() { return saves; }
    public void setSaves(long v) { saves = v; }
    public long getClicks() { return clicks; }
    public void setClicks(long v) { clicks = v; }
    public long getLeads() { return leads; }
    public void setLeads(long v) { leads = v; }
    public BigDecimal getSpend() { return spend; }
    public void setSpend(BigDecimal spend) { this.spend = spend; }
    public AppUser getRecordedBy() { return recordedBy; }
    public void setRecordedBy(AppUser recordedBy) { this.recordedBy = recordedBy; }
}
