package studio.frog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import studio.frog.domain.BrandDnaReport;

public interface BrandDnaReportRepository extends JpaRepository<BrandDnaReport, String> {
    List<BrandDnaReport> findTop200ByOrderByCreatedAtDesc();
}
