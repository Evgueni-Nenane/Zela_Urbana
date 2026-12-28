package mz.co.zelaurbana.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.AssignmentStatus;
import mz.co.zelaurbana.entity.OccurrenceAssignment;

@Repository
public interface OccurrenceAssignmentRepository extends JpaRepository<OccurrenceAssignment, Long> {

    List<OccurrenceAssignment> findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(String occurrenceId);

    Optional<OccurrenceAssignment> findFirstByOccurrence_OccurrenceIdAndStatusOrderByAssignmentIdDesc(
            String occurrenceId, AssignmentStatus status);

    Optional<OccurrenceAssignment> findFirstByOccurrence_OccurrenceIdOrderByAssignmentIdDesc(String occurrenceId);

    boolean existsByOccurrence_OccurrenceIdAndStatus(String occurrenceId, AssignmentStatus status);

    boolean existsByAssignedBy_UserId(Long userId);

    boolean existsByRespondedBy_UserId(Long userId);

    boolean existsByRequestedDerivation_DerivationId(Long derivationId);

    @Modifying
    @Query("delete from OccurrenceAssignment a where a.occurrence.occurrenceId = :occurrenceId")
    void deleteByOccurrence_OccurrenceId(@Param("occurrenceId") String occurrenceId);
}
