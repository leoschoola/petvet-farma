package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.VendaRequestDTO;
import br.com.petvetfarma.api.dto.VendaResponseDTO;
import br.com.petvetfarma.api.service.VendaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Venda no balcão: só dono e funcionário. */
@RestController
@RequestMapping("/vendas")
@PreAuthorize("hasAnyRole('DONO','FUNCIONARIO')")
@Tag(name = "Vendas", description = "Venda no balcão com desconto, troco e taxa do cartão")
public class VendaController {

    private final VendaService vendaService;

    public VendaController(VendaService vendaService) {
        this.vendaService = vendaService;
    }

    @PostMapping
    @Operation(summary = "Registra a venda e dá baixa no estoque (FEFO, só lotes na validade)")
    public ResponseEntity<VendaResponseDTO> registrar(@Valid @RequestBody VendaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vendaService.registrar(dto));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Comprovante da venda (taxa do cartão só para o dono)")
    public VendaResponseDTO buscar(@PathVariable Long id) {
        return vendaService.buscar(id);
    }
}
