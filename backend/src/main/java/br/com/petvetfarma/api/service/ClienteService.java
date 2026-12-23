package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AtualizarClienteRequestDTO;
import br.com.petvetfarma.api.dto.ClienteResponseDTO;
import br.com.petvetfarma.api.dto.ClienteResumoDTO;
import br.com.petvetfarma.api.dto.NovoClienteRequestDTO;
import br.com.petvetfarma.api.exception.AcessoNegadoException;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.mapper.ClienteMapper;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import br.com.petvetfarma.api.validacao.Documentos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClienteService {

    /** A busca por CPF começa no 3º dígito, como no protótipo. */
    static final int MINIMO_DIGITOS_BUSCA = 3;

    private final ClienteRepository clienteRepository;
    private final ClienteMapper clienteMapper;
    private final UsuarioLogadoService usuarioLogadoService;

    public ClienteService(ClienteRepository clienteRepository, ClienteMapper clienteMapper,
                          UsuarioLogadoService usuarioLogadoService) {
        this.clienteRepository = clienteRepository;
        this.clienteMapper = clienteMapper;
        this.usuarioLogadoService = usuarioLogadoService;
    }

    /** Busca do balcão: só dígitos → começo do CPF; com letras → parte do nome. */
    @Transactional(readOnly = true)
    public List<ClienteResumoDTO> buscar(String termo) {
        String texto = termo == null ? "" : termo.trim();
        String digitos = Documentos.apenasDigitos(texto);
        boolean pareceCpf = !digitos.isEmpty() && texto.matches("[\\d.\\-\\s]+");

        List<Cliente> encontrados;
        if (pareceCpf) {
            encontrados = digitos.length() < MINIMO_DIGITOS_BUSCA ? List.of()
                    : clienteRepository.findTop20ByCpfStartingWithOrderByNomeAsc(digitos);
        } else {
            encontrados = texto.length() < 2 ? List.of()
                    : clienteRepository.findTop20ByAnonimizadoEmIsNullAndNomeContainingIgnoreCaseOrderByNomeAsc(texto);
        }
        return encontrados.stream().map(clienteMapper::paraResumo).toList();
    }

    @Transactional
    public ClienteResponseDTO cadastrarNoBalcao(NovoClienteRequestDTO dto) {
        String cpf = Documentos.apenasDigitos(dto.cpf());
        if (clienteRepository.existsByCpf(cpf)) {
            throw new ConflitoException("cpf já cadastrado");
        }
        Cliente cliente = new Cliente(dto.nome().trim(), cpf, Documentos.apenasDigitos(dto.telefone()),
                vazioParaNulo(dto.email()), clienteMapper.paraEndereco(dto.endereco()));
        cliente.definirConsentimentoWhatsapp(Boolean.TRUE.equals(dto.consentimentoWhatsapp()));
        return clienteMapper.paraResponse(clienteRepository.save(cliente));
    }

    @Transactional(readOnly = true)
    public ClienteResponseDTO buscarPorId(Long id) {
        return clienteMapper.paraResponse(buscarAtivoComPermissao(id));
    }

    @Transactional
    public ClienteResponseDTO atualizar(Long id, AtualizarClienteRequestDTO dto) {
        // Trava: sem ela, salvar durante uma exclusão gravaria de volta os dados que acabaram de ser apagados.
        travar(id);
        Cliente cliente = buscarAtivoComPermissao(id);
        cliente.atualizarContato(dto.nome().trim(), Documentos.apenasDigitos(dto.telefone()),
                vazioParaNulo(dto.email()), clienteMapper.paraEndereco(dto.endereco()));
        cliente.definirConsentimentoWhatsapp(Boolean.TRUE.equals(dto.consentimentoWhatsapp()));
        return clienteMapper.paraResponse(cliente);
    }

    /**
     * Regra de posse, usada também pelo PetService. A equipe vê qualquer cliente;
     * o cliente só vê a si mesmo. Quem chama já passou pelo @PreAuthorize do controller.
     */
    @Transactional(readOnly = true)
    public Cliente buscarComPermissao(Long clienteId) {
        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("cliente não encontrado"));
        UsuarioLogado logado = usuarioLogadoService.atual();
        if (logado.perfil() == Perfil.CLIENTE
                && (cliente.getUsuario() == null || !cliente.getUsuario().getId().equals(logado.id()))) {
            throw new AcessoNegadoException("você só pode acessar os seus próprios dados");
        }
        return cliente;
    }

    /** Para mexer no cadastro ou vender: quem foi anonimizado não existe mais. O prontuário usa o método de cima. */
    @Transactional(readOnly = true)
    public Cliente buscarAtivoComPermissao(Long clienteId) {
        Cliente cliente = buscarComPermissao(clienteId);
        if (cliente.isAnonimizado()) {
            throw new RecursoNaoEncontradoException("cliente não encontrado");
        }
        return cliente;
    }

    /** Quem vai gravar algo do cliente trava antes de ler, para não cruzar com a exclusão do cadastro. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void travar(Long clienteId) {
        clienteRepository.travar(clienteId);
    }

    private static String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim().toLowerCase();
    }
}
