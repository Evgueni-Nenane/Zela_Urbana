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
public class DerivationScope {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long derivationScopeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "derivation_id", nullable = false)
    private Derivation derivation;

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
