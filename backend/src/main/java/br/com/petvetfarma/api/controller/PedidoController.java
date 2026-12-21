package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.CreditoDTO;
import br.com.petvetfarma.api.dto.PedidoRequestDTO;
import br.com.petvetfarma.api.dto.PedidoResponseDTO;
import br.com.petvetfarma.api.dto.PedidoResumoDTO;
import br.com.petvetfarma.api.dto.RecompraDTO;
import br.com.petvetfarma.api.dto.RetiradaRequestDTO;
import br.com.petvetfarma.api.service.PedidoService;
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

/**
 * Loja online. O cliente compra e acompanha; a equipe separa, entrega e registra a retirada.
 * A regra de posse ("este pedido é seu?") fica no service, porque depende do dado do banco.
 */
@RestController
@RequestMapping("/pedidos")
@Tag(name = "Pedidos", description = "Loja online: entrega em 3 km ou reserva com sinal de 20%")
public class PedidoController {

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Cria o pedido: reserva o estoque, usa o crédito e cobra pelo gateway (simulado)")
    public ResponseEntity<PedidoResponseDTO> criar(@Valid @RequestBody PedidoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.criar(dto));
    }

    @GetMapping("/meus")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Pedidos do cliente logado, do mais novo para o mais antigo")
    public List<PedidoResumoDTO> meus() {
        return pedidoService.meus();
    }

    @GetMapping("/comprar-de-novo")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Produtos que o cliente já comprou, online ou no balcão")
    public List<RecompraDTO> comprarDeNovo() {
        return pedidoService.comprarDeNovo();
    }

    @GetMapping("/credito")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Saldo de crédito na loja e o extrato")
    public CreditoDTO credito() {
        return pedidoService.credito();
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DONO','FUNCIONARIO')")
    @Operation(summary = "Fila da equipe: pedidos em andamento (ou os 100 últimos com ativos=false)")
    public List<PedidoResumoDTO> listar(@RequestParam(defaultValue = "true") boolean ativos) {
        return pedidoService.listarParaEquipe(ativos);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENTE','DONO','FUNCIONARIO')")
    @Operation(summary = "Pedido com a linha do tempo (cliente só vê o próprio)")
    public PedidoResponseDTO buscar(@PathVariable Long id) {
        return pedidoService.buscar(id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('CLIENTE','DONO','FUNCIONARIO')")
    @Operation(summary = "Cancela antes da separação: devolve o estoque; o sinal da reserva vira crédito")
    public PedidoResponseDTO cancelar(@PathVariable Long id) {
        return pedidoService.cancelar(id);
    }

    @PostMapping("/{id}/avancar")
    @PreAuthorize("hasAnyRole('DONO','FUNCIONARIO')")
    @Operation(summary = "Próximo passo da entrega: separando, saiu para entrega, entregue")
    public PedidoResponseDTO avancar(@PathVariable Long id) {
        return pedidoService.avancar(id);
    }

    @PostMapping("/{id}/retirada")
    @PreAuthorize("hasAnyRole('DONO','FUNCIONARIO')")
    @Operation(summary = "Cliente retirou a reserva: paga o restante no caixa do dia")
    public PedidoResponseDTO retirada(@PathVariable Long id, @Valid @RequestBody RetiradaRequestDTO dto) {
        return pedidoService.registrarRetirada(id, dto);
    }
}
