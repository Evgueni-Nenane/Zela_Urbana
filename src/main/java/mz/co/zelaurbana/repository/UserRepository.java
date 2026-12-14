package mz.co.zelaurbana.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmail(String email);

    @Override
    @EntityGraph(attributePaths = { "role", "responsibleEntity" })
    List<User> findAll();

    @Override
    @EntityGraph(attributePaths = { "role", "responsibleEntity" })
    Optional<User> findById(Long id);

    @EntityGraph(attributePaths = { "role", "responsibleEntity" })
    Optional<User> findByEmail(String email);
}
