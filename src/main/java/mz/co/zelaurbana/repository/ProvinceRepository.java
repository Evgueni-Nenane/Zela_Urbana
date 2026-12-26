package mz.co.zelaurbana.repository;

import java.util.List;

import mz.co.zelaurbana.entity.Province;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProvinceRepository extends JpaRepository<Province, Integer> {

    List<Province> findAllByOrderByNameAsc();
}
