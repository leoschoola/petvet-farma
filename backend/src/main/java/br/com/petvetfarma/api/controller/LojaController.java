package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.LojaResponseDTO;
import br.com.petvetfarma.api.service.LojaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * O controller só traduz HTTP: recebe a requisição, chama o service e devolve o DTO.
 * Nenhuma regra de negócio mora aqui.
 */
@RestController
@RequestMapping("/loja")
@Tag(name = "Loja", description = "Endereço, contato, horário e redes sociais")
public class LojaController {

    private final LojaService lojaService;

    public LojaController(LojaService lojaService) {
        this.lojaService = lojaService;
    }

    @GetMapping
    @Operation(summary = "Dados públicos da loja")
    public LojaResponseDTO buscar() {
        return lojaService.buscar();
    }
}
