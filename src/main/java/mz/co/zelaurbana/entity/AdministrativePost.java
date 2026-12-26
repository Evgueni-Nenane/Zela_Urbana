package mz.co.zelaurbana.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.locationtech.jts.geom.MultiPolygon;

@Entity
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AdministrativePost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long administrativePostId;

    @Column(length = 20)
    private String sourceId;

    @Column(length = 20, nullable = false)
    private String code;

    @Column(length = 150, nullable = false)
    private String name;

    @Column(columnDefinition = "geometry(MultiPolygon, 4326)")
    private MultiPolygon geometry;

    @ManyToOne(optional = false)
    @JoinColumn(name = "district_id", nullable = false)
    private District district;
}