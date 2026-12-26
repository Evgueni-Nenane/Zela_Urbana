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
public class District {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long districtId;

    @Column(length = 20)
    private String sourceId;

    @Column(length = 20, nullable = false)
    private String code;

    @Column(length = 150, nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "districtType", length = 30, nullable = false)
    private DistrictType type;

    @Column(columnDefinition = "geometry(MultiPolygon, 4326)")
    private MultiPolygon geometry;

    @ManyToOne(optional = false)
    @JoinColumn(name = "provinceId", nullable = false)
    private Province province;

}
