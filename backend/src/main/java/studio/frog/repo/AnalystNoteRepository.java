package studio.frog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import studio.frog.domain.AnalystNote;

public interface AnalystNoteRepository extends JpaRepository<AnalystNote, Long> {
    @EntityGraph(attributePaths = "author")
    List<AnalystNote> findTop50ByClientIdOrderByCreatedAtDesc(Long clientId);
}
