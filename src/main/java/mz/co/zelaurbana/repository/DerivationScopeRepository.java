package mz.co.zelaurbana.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.DerivationScope;

@Repository
public interface DerivationScopeRepository extends JpaRepository<DerivationScope, Long> {

    List<DerivationScope> findByDerivation_DerivationId(Long derivationId);

    List<DerivationScope> findByDerivation_DerivationIdIn(Collection<Long> derivationIds);
}
