package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.StatusHistory;

@Repository
public interface StatusHistoryRepository extends JpaRepository<StatusHistory, Long> {

    List<StatusHistory> findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(String occurrenceId);

    boolean existsByChangedBy_UserId(Long userId);

    @Modifying
    @Query("delete from StatusHistory h where h.occurrence.occurrenceId = :occurrenceId")
    void deleteByOccurrence_OccurrenceId(@Param("occurrenceId") String occurrenceId);
}
