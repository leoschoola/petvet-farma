package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AlterarAtivoRequestDTO;
import br.com.petvetfarma.api.dto.MembroEquipeRequestDTO;
import br.com.petvetfarma.api.dto.UsuarioResponseDTO;
import br.com.petvetfarma.api.service.EquipeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Anotação na classe vale para todos os métodos: tudo aqui é só do dono. */
@RestController
@RequestMapping("/equipe")
@PreAuthorize("hasRole('DONO')")
@Tag(name = "Equipe", description = "Funcionários e veterinários (só o dono)")
public class EquipeController {

    private final EquipeService equipeService;

    public EquipeController(EquipeService equipeService) {
        this.equipeService = equipeService;
    }

    @GetMapping
    @Operation(summary = "Lista a equipe")
    public List<UsuarioResponseDTO> listar() {
        return equipeService.listar();
    }

    @PostMapping
    @Operation(summary = "Cadastra um membro da equipe")
    public ResponseEntity<UsuarioResponseDTO> cadastrar(@Valid @RequestBody MembroEquipeRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(equipeService.cadastrar(dto));
    }

    @PatchMapping("/{id}/ativo")
    @Operation(summary = "Ativa ou desativa um membro da equipe")
    public UsuarioResponseDTO alterarAtivo(@PathVariable Long id, @Valid @RequestBody AlterarAtivoRequestDTO dto) {
        return equipeService.alterarAtivo(id, dto.ativo());
    }
}
