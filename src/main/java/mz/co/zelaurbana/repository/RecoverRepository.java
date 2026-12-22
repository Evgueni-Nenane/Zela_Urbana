package mz.co.zelaurbana.repository;

import mz.co.zelaurbana.entity.Recover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RecoverRepository extends JpaRepository<Recover, Long> {
    Optional<Recover> findByUser_UserIdAndGeneratedCode(Long userId, String code);
}
