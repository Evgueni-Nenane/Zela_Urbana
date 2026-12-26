package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.TeamAssignment;

@Repository
public interface TeamAssignmentRepository extends JpaRepository<TeamAssignment, Long> {

    List<TeamAssignment> findByOccurrence_OccurrenceIdOrderByTeamAssignmentIdAsc(String occurrenceId);

    boolean existsByTeam_TeamId(Long teamId);

    boolean existsByAssignedBy_UserId(Long userId);

    @Modifying
    @Query("delete from TeamAssignment a where a.occurrence.occurrenceId = :occurrenceId")
    void deleteByOccurrence_OccurrenceId(@Param("occurrenceId") String occurrenceId);
}
