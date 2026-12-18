package studio.frog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import studio.frog.domain.ContentItem;

public interface ContentItemRepository extends JpaRepository<ContentItem, Long> {
    List<ContentItem> findByClientIdOrderByPublishedOnDescIdDesc(Long clientId);
}
