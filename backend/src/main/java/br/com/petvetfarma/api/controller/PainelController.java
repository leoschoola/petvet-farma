package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.PainelDTO;
import br.com.petvetfarma.api.service.PainelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/painel")
@PreAuthorize("hasRole('DONO')")
@Tag(name = "Painel", description = "Resumo do negócio (só o dono)")
public class PainelController {

    private final PainelService painelService;

    public PainelController(PainelService painelService) {
        this.painelService = painelService;
    }

    @GetMapping
    @Operation(summary = "Faturamento, margem e o que pede atenção, num período de até 1 ano")
    public PainelDTO montar(@RequestParam LocalDate de, @RequestParam LocalDate ate) {
        return painelService.montar(de, ate);
    }
}
