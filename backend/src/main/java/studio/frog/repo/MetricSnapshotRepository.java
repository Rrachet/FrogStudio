package studio.frog.repo;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import studio.frog.domain.MetricSnapshot;

public interface MetricSnapshotRepository extends JpaRepository<MetricSnapshot, Long> {
    @Query("select s from MetricSnapshot s join fetch s.content c where c.client.id = :clientId and s.capturedOn <= :until order by s.capturedOn")
    List<MetricSnapshot> findForClientUntil(Long clientId, LocalDate until);

    List<MetricSnapshot> findByContentIdOrderByCapturedOnAsc(Long contentId);

    Optional<MetricSnapshot> findByContentIdAndCapturedOn(Long contentId, LocalDate capturedOn);

    void deleteByContentIdIn(Collection<Long> contentIds);
}
