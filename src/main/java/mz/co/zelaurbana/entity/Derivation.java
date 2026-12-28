package mz.co.zelaurbana.entity;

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
public class Derivation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long derivationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsible_id", nullable = false)
    private ResponsibleEntity responsibleEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_derivation_id")
    private Derivation parentDerivation;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 255)
    private String description;

    @Column(length = 255)
    private String contact;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean active = true;
}
