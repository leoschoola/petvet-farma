package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AbrirCaixaRequestDTO;
import br.com.petvetfarma.api.dto.CaixaResponseDTO;
import br.com.petvetfarma.api.dto.CaixaResumoDTO;
import br.com.petvetfarma.api.dto.FecharCaixaRequestDTO;
import br.com.petvetfarma.api.dto.LancamentoCaixaRequestDTO;
import br.com.petvetfarma.api.dto.VendaResumoDTO;
import br.com.petvetfarma.api.service.CaixaService;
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

import java.util.List;

/** Caixa diário: só dono e funcionário. */
@RestController
@RequestMapping("/caixa")
@PreAuthorize("hasAnyRole('DONO','FUNCIONARIO')")
@Tag(name = "Caixa", description = "Abertura, sangria, suprimento e fechamento do caixa do dia")
public class CaixaController {

    private final CaixaService caixaService;
    private final VendaService vendaService;

    public CaixaController(CaixaService caixaService, VendaService vendaService) {
        this.caixaService = caixaService;
        this.vendaService = vendaService;
    }

    @GetMapping("/atual")
    @Operation(summary = "Caixa aberto agora, com o resumo do dia (204 se não houver)")
    public ResponseEntity<CaixaResponseDTO> atual() {
        return caixaService.atual().map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/abrir")
    @Operation(summary = "Abre o caixa com o fundo de troco")
    public ResponseEntity<CaixaResponseDTO> abrir(@Valid @RequestBody AbrirCaixaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(caixaService.abrir(dto));
    }

    @PostMapping("/lancamentos")
    @Operation(summary = "Sangria (retirada) ou suprimento (reforço de troco)")
    public ResponseEntity<CaixaResponseDTO> lancar(@Valid @RequestBody LancamentoCaixaRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(caixaService.lancar(dto));
    }

    @PostMapping("/fechar")
    @Operation(summary = "Fecha o caixa com o dinheiro contado; diferença exige justificativa")
    public CaixaResponseDTO fechar(@Valid @RequestBody FecharCaixaRequestDTO dto) {
        return caixaService.fechar(dto);
    }

    @GetMapping
    @PreAuthorize("hasRole('DONO')")
    @Operation(summary = "Histórico de caixas (só o dono)")
    public List<CaixaResumoDTO> historico() {
        return caixaService.historico();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Resumo de um caixa")
    public CaixaResponseDTO buscar(@PathVariable Long id) {
        return caixaService.buscar(id);
    }

    @GetMapping("/{id}/vendas")
    @Operation(summary = "Vendas de um caixa, da mais recente para a mais antiga")
    public List<VendaResumoDTO> vendas(@PathVariable Long id) {
        return vendaService.listarDoCaixa(id);
    }
}
