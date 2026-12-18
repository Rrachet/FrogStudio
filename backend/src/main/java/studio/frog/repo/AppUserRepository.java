package studio.frog.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import studio.frog.domain.AppUser;
import studio.frog.domain.Role;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<AppUser> findByRoleOrderByCompanyNameAsc(Role role);
    List<AppUser> findByRoleAndAnalystIdOrderByCompanyNameAsc(Role role, Long analystId);
    List<AppUser> findAllByOrderByRoleAscFullNameAsc();
    long countByRole(Role role);
}
