package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.Derivation;

@Repository
public interface DerivationRepository extends JpaRepository<Derivation, Long> {

    List<Derivation> findByResponsibleEntity_ResponsibleId(Long responsibleId);

    boolean existsByParentDerivation_DerivationId(Long derivationId);
}
