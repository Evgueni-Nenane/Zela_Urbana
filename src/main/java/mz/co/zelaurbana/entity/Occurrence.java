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
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long occurrenceId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = Length.LONG32)
    private String description;

    @Column(columnDefinition = "geography(Point, 4326)", nullable = false)
    private Point coordenate;

    @Column(nullable = false)
    public OccurrenceStatus status;

    @Column(nullable = false)
    private LocalDateTime registrationDate;

    @Column(nullable = true)
    private LocalDateTime lastUpdateDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoryId", nullable = false)
    private Category category;

    @OneToMany(mappedBy = "occurrence_id", cascade = CascadeType.ALL)
    private List<Evidence> evidences = new ArrayList<>();

    @Transient  
    public double getLatitude() {
        return coordenate != null ? coordenate.getY() : 0;
    }

    @Transient
    public double getLongitude() {
        return coordenate !=null ? coordenate.getX() : 0;
    }
}
