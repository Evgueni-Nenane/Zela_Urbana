package mz.co.zelaurbana.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.Session;
import mz.co.zelaurbana.entity.User;

@Repository
public interface SessionRepository extends JpaRepository<Session, Long> {

    Optional<Session> findByToken(String token);

    @Query("""
            select s from Session s
            join fetch s.user u
            left join fetch u.role r
            left join fetch r.permissions
            left join fetch u.responsibleEntity
            left join fetch u.derivation
            left join fetch u.team
            where s.token = :token
            """)
    Optional<Session> findByTokenWithUser(@Param("token") String token);

    @Query("""
            select s from Session s
            where s.user = :user and s.isActive = true
            order by s.startTime desc
            """)
    List<Session> findActiveByUser(@Param("user") User user);

    long deleteByExpirationTimeBefore(LocalDateTime dateTime);

    long deleteByUser(User user);
}
