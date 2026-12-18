package studio.frog.domain;

import jakarta.persistence.*;
import java.time.Instant;
import studio.frog.domain.Enums.NoteKind;

@Entity
@Table(name = "analyst_note")
public class AnalystNote {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "client_id") private AppUser client;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "author_id") private AppUser author;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private NoteKind kind;
    @Column(nullable = false) private String title;
    @Column(nullable = false, columnDefinition = "TEXT") private String body;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public AppUser getClient() { return client; }
    public void setClient(AppUser client) { this.client = client; }
    public AppUser getAuthor() { return author; }
    public void setAuthor(AppUser author) { this.author = author; }
    public NoteKind getKind() { return kind; }
    public void setKind(NoteKind kind) { this.kind = kind; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Instant getCreatedAt() { return createdAt; }
}
