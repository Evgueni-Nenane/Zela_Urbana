package mz.co.zelaurbana.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.locationtech.jts.geom.MultiPolygon;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Neighborhood {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long neighborhoodId;

    @Column(length = 20, unique = true)
    private String sourceId;

    @Column(length = 150, nullable = false)
    private String name;

    @Column(columnDefinition = "geometry(MultiPolygon, 4326)")
    private MultiPolygon geometry;

    @ManyToOne(optional = false)
    @JoinColumn(name = "district_id", nullable = false)
    private District district;

    @ManyToOne
    @JoinColumn(name = "administrative_post_id")
    private AdministrativePost administrativePost;

}
