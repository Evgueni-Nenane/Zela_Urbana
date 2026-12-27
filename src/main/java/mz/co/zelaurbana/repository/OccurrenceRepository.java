package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.Occurrence;

@Repository
public interface OccurrenceRepository extends JpaRepository<Occurrence, String> {

    List<Occurrence> findByTeam_TeamId(Long teamId);

    boolean existsByTeam_TeamId(Long teamId);

    List<Occurrence> findByDerivation_DerivationId(Long derivationId);

    List<Occurrence> findByResponsibleEntity_ResponsibleId(Long responsibleId);

    boolean existsByDerivation_DerivationId(Long derivationId);

    List<Occurrence> findAllByOrderByRegistrationDateDesc();

    List<Occurrence> findByCreatedBy_UserIdOrderByRegistrationDateDesc(Long userId);
}
