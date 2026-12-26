package mz.co.zelaurbana.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

@Entity
@Table(name = "users")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class User implements Serializable {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userId;

    @Column(nullable = false, length = 45)
    private String name;

    @Column(nullable = false, length = 45)
    private String lastname;

    @Column(nullable = false, length = 45, unique = true)
    private String email;

    @Column(nullable = false, length = 10)
    private String contact;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 45)
    private boolean isActive;

    @Column(nullable = false, length = 45)
    private LocalDateTime registrationDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roleId", nullable = false)
    private Role role;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsibleId")
    private ResponsibleEntity responsibleEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "derivation_id")
    private Derivation derivation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private OperationalTeam team;

    @OneToMany(mappedBy = "user")
    private List<Session> sessions = new ArrayList<>();

    public String fullName() {
        return name + ' ' + lastname;
    }

}
