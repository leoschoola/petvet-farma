package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.ReceitaBalcaoDTO;
import br.com.petvetfarma.api.service.ReceitaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Receitas no balcão", description = "O que a veterinária receitou, para vender com um toque")
public class ReceitaController {

    private final ReceitaService receitaService;

    public ReceitaController(ReceitaService receitaService) {
        this.receitaService = receitaService;
    }

    @GetMapping("/clientes/{id}/receitas")
    @PreAuthorize("hasAnyRole('DONO','FUNCIONARIO')")
    @Operation(summary = "Receitas assinadas dos pets do cliente (últimos 180 dias)")
    public List<ReceitaBalcaoDTO> doCliente(@PathVariable Long id) {
        return receitaService.doCliente(id);
    }
}
