package mz.co.zelaurbana.repository;

import mz.co.zelaurbana.entity.AdministrativePost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdministrativePostRepository extends JpaRepository<AdministrativePost, Long> {
}
