package mz.co.zelaurbana;

import mz.co.zelaurbana.service.AdministrativePostImportService;
import mz.co.zelaurbana.service.DistrictImportService;
import mz.co.zelaurbana.service.NeighborhoodImportService;
import mz.co.zelaurbana.service.ProvinceImportService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;

@SpringBootApplication
public class ZelaUrbanaApplication {

	public static void main(String[] args) {
		SpringApplication.run(ZelaUrbanaApplication.class, args);
	}


//	@Bean
//	@Order(1)
//    CommandLineRunner importProvinces(ProvinceImportService service) {
//		return args -> service.importProvinces();
//	}
//
//	@Bean
//	@Order(2)
//	CommandLineRunner importDistricts(
//			DistrictImportService service
//	) {
//		return args -> service.importDistricts();
//	}
//
//	@Bean
//	@Order(3)
//	CommandLineRunner importAdministrativePosts(
//			AdministrativePostImportService service
//	) {
//		return args -> service.importAdministrativePosts();
//	}
//
//	@Bean
//	@Order(4)
//	CommandLineRunner importNeighborhoods(
//			NeighborhoodImportService service
//	) {
//		return args -> service.importNeighborhoods();
//	}
}
