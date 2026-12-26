package mz.co.zelaurbana.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.EntityScope;

@Repository
public interface EntityScopeRepository extends JpaRepository<EntityScope, Long> {

    List<EntityScope> findByResponsibleEntity_ResponsibleId(Long responsibleId);
}
