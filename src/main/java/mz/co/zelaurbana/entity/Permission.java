package mz.co.zelaurbana.entity;

import java.io.Serializable;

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
public class Permission implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long permissionId;

    @Column(nullable = false, length = 80, unique = true)
    private String name;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(name = "entity_assignable", nullable = false)
    private boolean entityAssignable;
}
