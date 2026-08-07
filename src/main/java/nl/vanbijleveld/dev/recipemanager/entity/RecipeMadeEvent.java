package nl.vanbijleveld.dev.recipemanager.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "recipe_made_event")
public class RecipeMadeEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "recipe", nullable = false)
    private Long recipeId;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "made_at", nullable = false)
    private LocalDateTime madeAt;

}
