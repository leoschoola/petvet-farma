package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AtualizarClienteRequestDTO;
import br.com.petvetfarma.api.dto.ClienteResponseDTO;
import br.com.petvetfarma.api.dto.ClienteResumoDTO;
import br.com.petvetfarma.api.dto.ConfirmarSenhaRequestDTO;
import br.com.petvetfarma.api.dto.NovoClienteRequestDTO;
import br.com.petvetfarma.api.dto.PetRequestDTO;
import br.com.petvetfarma.api.dto.PetResponseDTO;
import br.com.petvetfarma.api.dto.PreviaExclusaoDTO;
import br.com.petvetfarma.api.service.AnonimizacaoService;
import br.com.petvetfarma.api.service.ClienteService;
import br.com.petvetfarma.api.service.PetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Rotas de cliente. Duas camadas de proteção:
 * o {@code @PreAuthorize} diz QUEM pode chamar; o service confere SE o dado é seu.
 */
@RestController
@RequestMapping("/clientes")
@Tag(name = "Clientes", description = "Tutores e os pets de cada um")
public class ClienteController {

    private static final String EQUIPE = "hasAnyRole('DONO','FUNCIONARIO','VETERINARIO')";

    private final ClienteService clienteService;
    private final PetService petService;
    private final AnonimizacaoService anonimizacaoService;

    public ClienteController(ClienteService clienteService, PetService petService,
                             AnonimizacaoService anonimizacaoService) {
        this.clienteService = clienteService;
        this.petService = petService;
        this.anonimizacaoService = anonimizacaoService;
    }

    @GetMapping
    @PreAuthorize(EQUIPE)
    @Operation(summary = "Busca por começo do CPF (a partir de 3 dígitos) ou parte do nome")
    public List<ClienteResumoDTO> buscar(@RequestParam(name = "busca", defaultValue = "") String busca) {
        return clienteService.buscar(busca);
    }

    @PostMapping
    @PreAuthorize(EQUIPE)
    @Operation(summary = "Cadastra cliente no balcão (sem login)")
    public ResponseEntity<ClienteResponseDTO> cadastrar(@Valid @RequestBody NovoClienteRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clienteService.cadastrarNoBalcao(dto));
    }

    // Sem @PreAuthorize de perfil: qualquer pessoa logada chega, e o service barra
    // o cliente que tentar ver outro cliente (403).
    @GetMapping("/{id}")
    @Operation(summary = "Dados do cliente (equipe, ou o próprio cliente)")
    public ClienteResponseDTO buscarPorId(@PathVariable Long id) {
        return clienteService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza contato, endereço e consentimento (equipe, ou o próprio cliente)")
    public ClienteResponseDTO atualizar(@PathVariable Long id, @Valid @RequestBody AtualizarClienteRequestDTO dto) {
        return clienteService.atualizar(id, dto);
    }

    @GetMapping("/{id}/anonimizacao")
    @PreAuthorize("hasAnyRole('DONO','CLIENTE')")
    @Operation(summary = "O que se perde com a exclusão (crédito na loja), para avisar antes de confirmar")
    public PreviaExclusaoDTO previaDaExclusao(@PathVariable Long id) {
        return anonimizacaoService.previa(id);
    }

    // POST e não DELETE: a linha não é apagada, e o corpo leva a senha (DELETE com corpo é mal suportado por proxies).
    @PostMapping("/{id}/anonimizacao")
    @PreAuthorize("hasAnyRole('DONO','CLIENTE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "LGPD: remove os dados pessoais, sem volta (o próprio cliente ou o dono, com a senha de quem pede)")
    public void anonimizar(@PathVariable Long id, @Valid @RequestBody ConfirmarSenhaRequestDTO dto, HttpServletRequest request) {
        anonimizacaoService.anonimizar(id, dto.senha(), request.getRemoteAddr());
    }

    @GetMapping("/{id}/pets")
    @Operation(summary = "Pets ativos do cliente")
    public List<PetResponseDTO> listarPets(@PathVariable Long id) {
        return petService.listarDoCliente(id);
    }

    @PostMapping("/{id}/pets")
    @Operation(summary = "Cadastra um pet para o cliente")
    public ResponseEntity<PetResponseDTO> cadastrarPet(@PathVariable Long id, @Valid @RequestBody PetRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(petService.cadastrar(id, dto));
    }
}
