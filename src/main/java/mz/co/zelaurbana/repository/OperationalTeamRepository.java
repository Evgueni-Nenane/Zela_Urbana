package mz.co.zelaurbana.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.OperationalTeam;

@Repository
public interface OperationalTeamRepository extends JpaRepository<OperationalTeam, Long> {

    List<OperationalTeam> findByDerivation_DerivationId(Long derivationId);

    Optional<OperationalTeam> findByLeader_UserId(Long userId);

    boolean existsByLeader_UserId(Long userId);
}
