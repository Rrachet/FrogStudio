package studio.frog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import studio.frog.domain.Lead;

public interface LeadRepository extends JpaRepository<Lead, Long> {
    @EntityGraph(attributePaths = "report")
    List<Lead> findTop300ByOrderByCreatedAtDesc();
}
