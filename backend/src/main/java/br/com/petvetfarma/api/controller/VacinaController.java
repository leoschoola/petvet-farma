package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AnularVacinaRequestDTO;
import br.com.petvetfarma.api.dto.VacinaDTO;
import br.com.petvetfarma.api.dto.VacinaProximaDTO;
import br.com.petvetfarma.api.dto.VacinaRequestDTO;
import br.com.petvetfarma.api.service.VacinaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Vacinas", description = "Carteira de vacinas e lembretes de próxima dose")
public class VacinaController {

    private final VacinaService vacinaService;

    public VacinaController(VacinaService vacinaService) {
        this.vacinaService = vacinaService;
    }

    @PostMapping("/pets/{id}/vacinas")
    @PreAuthorize("hasRole('VETERINARIO')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra uma vacina aplicada")
    public VacinaDTO registrar(@PathVariable Long id, @Valid @RequestBody VacinaRequestDTO dto) {
        return vacinaService.registrar(id, dto);
    }

    @PostMapping("/vacinas/{id}/anular")
    @PreAuthorize("hasRole('VETERINARIO')")
    @Operation(summary = "Anula um registro feito por engano (fica no histórico, sai dos lembretes)")
    public VacinaDTO anular(@PathVariable Long id, @Valid @RequestBody AnularVacinaRequestDTO dto) {
        return vacinaService.anular(id, dto);
    }

    @GetMapping("/pets/{id}/vacinas")
    @Operation(summary = "Carteira de vacinas (equipe ou o tutor)")
    public List<VacinaDTO> carteira(@PathVariable Long id) {
        return vacinaService.carteira(id);
    }

    @GetMapping("/vacinas/proximas")
    @PreAuthorize("hasAnyRole('DONO','FUNCIONARIO','VETERINARIO')")
    @Operation(summary = "Próximas doses (e atrasadas) nos próximos N dias")
    public List<VacinaProximaDTO> proximas(@RequestParam(defaultValue = "30") int dias) {
        return vacinaService.proximas(dias);
    }
}
