package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.OccurrenceReferral;

@Repository
public interface OccurrenceReferralRepository extends JpaRepository<OccurrenceReferral, Long> {

    List<OccurrenceReferral> findByOccurrence_OccurrenceIdOrderByReferralIdAsc(String occurrenceId);

    boolean existsByReferredBy_UserId(Long userId);

    boolean existsByOccurrence_OccurrenceId(String occurrenceId);

    boolean existsByFromDerivation_DerivationId(Long derivationId);

    boolean existsByToDerivation_DerivationId(Long derivationId);

    @Modifying
    @Query("delete from OccurrenceReferral r where r.occurrence.occurrenceId = :occurrenceId")
    void deleteByOccurrence_OccurrenceId(@Param("occurrenceId") String occurrenceId);
}
