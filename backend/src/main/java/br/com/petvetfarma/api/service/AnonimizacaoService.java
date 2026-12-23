package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.PreviaExclusaoDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.AnonimizacaoRepository;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.CreditoClienteRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Direito de exclusão da LGPD (gap P8). "Excluir" aqui é anonimizar: dados pessoais somem de todas as tabelas, e os
 * números da loja (vendas, estoque, caixa) continuam fechando. A exceção é o prontuário: a norma do CFMV obriga a
 * guardar por 5 anos, com o nome do tutor que está na assinatura (decisão 0009).
 */
@Service
public class AnonimizacaoService {

    private final ClienteService clienteService;
    private final ClienteRepository clienteRepository;
    private final AnonimizacaoRepository anonimizacaoRepository;
    private final CreditoClienteRepository creditoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConferenciaDeSenhaService conferenciaDeSenha;
    private final Clock relogio;

    public AnonimizacaoService(ClienteService clienteService, ClienteRepository clienteRepository,
                               AnonimizacaoRepository anonimizacaoRepository, CreditoClienteRepository creditoRepository,
                               UsuarioRepository usuarioRepository, ConferenciaDeSenhaService conferenciaDeSenha, Clock relogio) {
        this.clienteService = clienteService;
        this.clienteRepository = clienteRepository;
        this.anonimizacaoRepository = anonimizacaoRepository;
        this.creditoRepository = creditoRepository;
        this.usuarioRepository = usuarioRepository;
        this.conferenciaDeSenha = conferenciaDeSenha;
        this.relogio = relogio;
    }

    /** O que a tela precisa avisar antes de confirmar: o crédito na loja se perde. */
    @Transactional(readOnly = true)
    public PreviaExclusaoDTO previa(Long clienteId) {
        clienteService.buscarAtivoComPermissao(clienteId);
        return new PreviaExclusaoDTO(creditoRepository.saldo(clienteId));
    }

    /** Tudo ou nada: se uma das tabelas falhar, o rollback desfaz as outras e ninguém fica meio anônimo. */
    @Transactional
    public void anonimizar(Long clienteId, String senha, String ip) {
        // Trava primeiro: um pedido feito ao mesmo tempo espera, e depois não acha mais a conta.
        Cliente cliente = clienteRepository.travar(clienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("cliente não encontrado"));
        clienteService.buscarAtivoComPermissao(clienteId);
        Usuario quem = conferenciaDeSenha.conferir(senha, ip);

        if (anonimizacaoRepository.temPedidoEmAndamento(clienteId)) {
            throw new RegraNegocioException("há pedido ou reserva em andamento: conclua ou cancele antes de excluir o cadastro");
        }

        Usuario conta = cliente.getUsuario();
        anonimizacaoRepository.limparRastros(clienteId, conta == null ? null : conta.getId());
        cliente.anonimizar(quem.getId(), LocalDateTime.now(relogio));
        if (conta != null) {
            usuarioRepository.travar(conta.getId()).orElseThrow().anonimizar();
        }
    }
}
