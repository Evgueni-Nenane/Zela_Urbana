package mz.co.zelaurbana.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.locationtech.jts.geom.Point;
import org.hibernate.Length;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class Occurrence implements Serializable {

    @Id
    private String occurrenceId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = Length.LONG32)
    private String description;

    @Column(length = 150)
    private String street;

    @Column(columnDefinition = "geography(Point, 4326)", nullable = false)
    private Point coordinate;

    @Column(nullable = false)
    public OccurrenceStatus status;

    @Column(nullable = false)
    private LocalDateTime registrationDate;

    @Column(nullable = true)
    private LocalDateTime lastUpdateDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoryId", nullable = false)
    private Category category;

    @ManyToOne(optional = false)
    @JoinColumn(name = "provinceId", nullable = false)
    private Province province;

    @ManyToOne(optional = false)
    @JoinColumn(name = "districtId", nullable = false)
    private District district;

    @ManyToOne
    @JoinColumn(name = "neighborhoodId")
    private Neighborhood neighborhood;

    @ManyToOne
    @JoinColumn(name = "administrativePostId")
    private AdministrativePost administrativePost;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_entity_id")
    private ResponsibleEntity responsibleEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "derivation_id")
    private Derivation derivation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private OperationalTeam team;

    @Enumerated(EnumType.STRING)
    @Column(name = "routing_issue", length = 40)
    private RoutingIssue routingIssue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    @OneToMany(mappedBy = "occurrence", cascade = CascadeType.ALL)
    private List<Evidence> evidences = new ArrayList<>();

    @Transient  
    public double getLatitude() {
        return coordinate != null ? coordinate.getY() : 0;
    }

    @Transient
    public double getLongitude() {
        return coordinate !=null ? coordinate.getX() : 0;
    }
}
