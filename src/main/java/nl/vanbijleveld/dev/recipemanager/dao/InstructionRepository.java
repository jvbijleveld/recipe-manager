package nl.vanbijleveld.dev.recipemanager.dao;

import nl.vanbijleveld.dev.recipemanager.entity.Instruction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InstructionRepository extends JpaRepository<Instruction, UUID> {
}
