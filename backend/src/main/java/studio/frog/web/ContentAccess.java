package studio.frog.web;

import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import studio.frog.domain.*;
import studio.frog.repo.*;

/** Who may see or change which client's data. */
@Component
public class ContentAccess {
    private final AppUserRepository users;
    private final ContentItemRepository content;
    private final MetricSnapshotRepository snapshots;

    public ContentAccess(AppUserRepository users, ContentItemRepository content, MetricSnapshotRepository snapshots) {
        this.users = users;
        this.content = content;
        this.snapshots = snapshots;
    }

    /** Analysts may work on their assigned clients; admins on every client. */
    public AppUser clientFor(AppUser actor, Long clientId) {
        AppUser client = users.findById(clientId).filter(u -> u.getRole() == Role.CLIENT).orElseThrow(() -> ApiException.notFound("Client"));
        if (actor.getRole() == Role.ADMIN) return client;
        if (actor.getRole() == Role.ANALYST && client.getAnalyst() != null && client.getAnalyst().getId().equals(actor.getId())) return client;
        throw ApiException.forbidden();
    }

    public ContentItem contentFor(AppUser actor, Long contentId) {
        ContentItem c = content.findById(contentId).orElseThrow(() -> ApiException.notFound("Content"));
        if (actor.getRole() == Role.CLIENT) {
            if (!c.getClient().getId().equals(actor.getId())) throw ApiException.notFound("Content");
        } else {
            clientFor(actor, c.getClient().getId());
        }
        return c;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> history(AppUser actor, Long contentId) {
        ContentItem c = contentFor(actor, contentId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (MetricSnapshot s : snapshots.findByContentIdOrderByCapturedOnAsc(c.getId())) out.add(snapshotView(s));
        return out;
    }

    static Map<String, Object> snapshotView(MetricSnapshot s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("capturedOn", s.getCapturedOn().toString());
        m.put("impressions", s.getImpressions());
        m.put("reach", s.getReach());
        m.put("views", s.getViews());
        m.put("likes", s.getLikes());
        m.put("comments", s.getComments());
        m.put("shares", s.getShares());
        m.put("saves", s.getSaves());
        m.put("clicks", s.getClicks());
        m.put("leads", s.getLeads());
        m.put("spend", s.getSpend());
        return m;
    }
}
