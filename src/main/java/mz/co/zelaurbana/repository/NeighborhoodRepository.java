package mz.co.zelaurbana.repository;

import java.util.List;

import mz.co.zelaurbana.entity.Neighborhood;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NeighborhoodRepository extends JpaRepository<Neighborhood, Long> {

    List<Neighborhood> findAllByOrderByNameAsc();

    List<Neighborhood> findByDistrict_DistrictIdOrderByNameAsc(Long districtId);

    List<Neighborhood> findByAdministrativePost_AdministrativePostIdOrderByNameAsc(Long administrativePostId);
}
