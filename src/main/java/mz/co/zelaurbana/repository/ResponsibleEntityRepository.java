package mz.co.zelaurbana.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.ResponsibleEntity;

@Repository
public interface ResponsibleEntityRepository extends JpaRepository<ResponsibleEntity, Long> {

    @Override
    @EntityGraph(attributePaths = { "categories", "headUser" })
    List<ResponsibleEntity> findAll();

    @Override
    @EntityGraph(attributePaths = { "categories", "headUser" })
    Optional<ResponsibleEntity> findById(Long id);

    @EntityGraph(attributePaths = { "categories", "headUser" })
    List<ResponsibleEntity> findByCategories_CategoryId(Long categoryId);

    Optional<ResponsibleEntity> findByHeadUser_UserId(Long userId);

    boolean existsByHeadUser_UserId(Long userId);
}
