package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.PetRequestDTO;
import br.com.petvetfarma.api.dto.PetResponseDTO;
import br.com.petvetfarma.api.service.PetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pets")
@Tag(name = "Pets", description = "Ver, editar e desativar um pet (equipe, ou o tutor)")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dados do pet")
    public PetResponseDTO buscar(@PathVariable Long id) {
        return petService.buscar(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza o pet")
    public PetResponseDTO atualizar(@PathVariable Long id, @Valid @RequestBody PetRequestDTO dto) {
        return petService.atualizar(id, dto);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Desativa o pet (o histórico é mantido)")
    public ResponseEntity<Void> desativar(@PathVariable Long id) {
        petService.desativar(id);
        return ResponseEntity.noContent().build();
    }
}
