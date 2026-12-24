package mz.co.zelaurbana.repository;

import mz.co.zelaurbana.entity.Occurrence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OccurrenceRepository extends JpaRepository<Occurrence, String> {
}
