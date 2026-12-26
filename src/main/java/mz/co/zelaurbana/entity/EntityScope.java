package mz.co.zelaurbana.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;

@Entity
@Check(constraints = EntityScope.EXACTLY_ONE_TERRITORY)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class EntityScope {

    public static final String EXACTLY_ONE_TERRITORY =
            "(province_id IS NOT NULL AND district_id IS NULL AND administrative_post_id IS NULL AND neighborhood_id IS NULL) OR "
                    + "(province_id IS NULL AND district_id IS NOT NULL AND administrative_post_id IS NULL AND neighborhood_id IS NULL) OR "
                    + "(province_id IS NULL AND district_id IS NULL AND administrative_post_id IS NOT NULL AND neighborhood_id IS NULL) OR "
                    + "(province_id IS NULL AND district_id IS NULL AND administrative_post_id IS NULL AND neighborhood_id IS NOT NULL)";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long entityScopeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsible_id", nullable = false)
    private ResponsibleEntity responsibleEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "province_id")
    private Province province;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id")
    private District district;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "administrative_post_id")
    private AdministrativePost administrativePost;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "neighborhood_id")
    private Neighborhood neighborhood;
}
