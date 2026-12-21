package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.EntregaCepDTO;
import br.com.petvetfarma.api.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Público: qualquer visitante pode perguntar se a loja entrega no CEP dele. */
@RestController
@RequestMapping("/entrega")
@Tag(name = "Entrega", description = "Área de entrega (até 3 km) e frete")
public class EntregaController {

    private final PedidoService pedidoService;

    public EntregaController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @GetMapping("/cep/{cep}")
    @Operation(summary = "A loja entrega neste CEP? Se sim, qual o frete")
    public EntregaCepDTO consultar(@PathVariable String cep) {
        return pedidoService.consultarCep(cep);
    }
}
