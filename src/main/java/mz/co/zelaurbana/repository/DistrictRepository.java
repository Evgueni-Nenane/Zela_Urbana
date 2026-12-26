package mz.co.zelaurbana.repository;

import java.util.List;

import mz.co.zelaurbana.entity.District;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DistrictRepository extends JpaRepository<District, Long> {

    List<District> findAllByOrderByNameAsc();

    List<District> findByProvince_ProvinceIdOrderByNameAsc(Integer provinceId);
}
