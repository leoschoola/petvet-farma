package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AlertasEstoqueDTO;
import br.com.petvetfarma.api.dto.BaixaEstoqueRequestDTO;
import br.com.petvetfarma.api.dto.EntradaEstoqueRequestDTO;
import br.com.petvetfarma.api.dto.EstoqueItemDTO;
import br.com.petvetfarma.api.dto.EstoqueProdutoDTO;
import br.com.petvetfarma.api.service.EstoqueService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Estoque: a veterinária consulta (farmácia), dono e funcionário movimentam. */
@RestController
@RequestMapping("/estoque")
@PreAuthorize("hasAnyRole('DONO','FUNCIONARIO','VETERINARIO')")
@Tag(name = "Estoque", description = "Saldo, lotes, livro-razão, entradas, baixas e alertas")
public class EstoqueController {

    private static final String MOVIMENTA = "hasAnyRole('DONO','FUNCIONARIO')";

    private final EstoqueService estoqueService;

    public EstoqueController(EstoqueService estoqueService) {
        this.estoqueService = estoqueService;
    }

    @GetMapping
    @Operation(summary = "Saldo de cada produto, com estoque mínimo e próxima validade")
    public List<EstoqueItemDTO> listar(@RequestParam(defaultValue = "") String busca,
                                       @RequestParam(required = false) Long categoriaId) {
        return estoqueService.listar(busca, categoriaId);
    }

    @GetMapping("/produtos/{produtoId}")
    @Operation(summary = "Lotes e últimas movimentações de um produto (custo só para o dono)")
    public EstoqueProdutoDTO detalhar(@PathVariable Long produtoId) {
        return estoqueService.detalhar(produtoId);
    }

    @GetMapping("/alertas")
    @Operation(summary = "Lotes vencidos ou vencendo em N dias e produtos abaixo do mínimo")
    public AlertasEstoqueDTO alertas(@RequestParam(defaultValue = "30") int dias) {
        return estoqueService.alertas(dias);
    }

    @PostMapping("/entradas")
    @PreAuthorize(MOVIMENTA)
    @Operation(summary = "Entrada de mercadoria (ou ajuste positivo de inventário)")
    public ResponseEntity<EstoqueProdutoDTO> entrada(@Valid @RequestBody EntradaEstoqueRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estoqueService.registrarEntrada(dto));
    }

    @PostMapping("/baixas")
    @PreAuthorize(MOVIMENTA)
    @Operation(summary = "Baixa por ajuste ou perda; sem lote, segue FEFO")
    public ResponseEntity<EstoqueProdutoDTO> baixa(@Valid @RequestBody BaixaEstoqueRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estoqueService.registrarBaixa(dto));
    }
}
