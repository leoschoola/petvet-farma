package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.RacaResponseDTO;
import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.service.RacaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/racas")
@Tag(name = "Raças", description = "Lista de raças por espécie")
public class RacaController {

    private final RacaService racaService;

    public RacaController(RacaService racaService) {
        this.racaService = racaService;
    }

    // ?especie=GATO vira Especie.GATO sozinho. Um valor inválido (ex.: PEIXE) dá 400.
    @GetMapping
    @Operation(summary = "Raças de cães ou de gatos")
    public List<RacaResponseDTO> listar(@RequestParam Especie especie) {
        return racaService.listar(especie);
    }
}
