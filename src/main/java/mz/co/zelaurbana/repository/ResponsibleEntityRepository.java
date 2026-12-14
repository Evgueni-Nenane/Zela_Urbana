package mz.co.zelaurbana.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.ResponsibleEntity;

@Repository
public interface ResponsibleEntityRepository extends JpaRepository<ResponsibleEntity, Long> {
}
