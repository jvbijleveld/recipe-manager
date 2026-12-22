package nl.vanbijleveld.dev.recipemanager.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "recipe_made_event")
public class RecipeMadeEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "recipe", nullable = false)
    private UUID recipeId;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "made_at", nullable = false)
    private LocalDateTime madeAt;

}
