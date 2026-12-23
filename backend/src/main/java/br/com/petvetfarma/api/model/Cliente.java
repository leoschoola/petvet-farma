package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** O tutor dos pets. Pode existir sem login (cadastrado no balcão). */
@Entity
@Table(name = "cliente")
public class Cliente {

    /** O que vendas e pedidos antigos passam a mostrar no lugar do nome. */
    public static final String NOME_REMOVIDO = "Cadastro removido";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY: o usuário só é buscado no banco se alguém chamar getUsuario().
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    @Column(nullable = false, length = 120)
    private String nome;

    // Daqui até a UF, nulo só depois de anonimizado. Quem garante é o CHECK cliente_completo_ou_anonimizado (V8).
    @Column(length = 11, unique = true)
    private String cpf;

    @Column(length = 11)
    private String telefone;

    @Column(length = 160)
    private String email;

    @Column(length = 8)
    private String cep;

    @Column(length = 160)
    private String logradouro;

    @Column(length = 20)
    private String numero;

    @Column(length = 80)
    private String complemento;

    @Column(length = 80)
    private String bairro;

    @Column(length = 80)
    private String cidade;

    @Column(length = 2)
    private String uf;

    @Column(name = "consentimento_whatsapp", nullable = false)
    private boolean consentimentoWhatsapp;

    @Column(name = "consentimento_em")
    private LocalDateTime consentimentoEm;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    @Column(name = "anonimizado_em")
    private LocalDateTime anonimizadoEm;

    /** Quem confirmou a exclusão: o próprio cliente ou o dono. É a prova de que o pedido foi atendido. */
    @Column(name = "anonimizado_por")
    private Long anonimizadoPor;

    protected Cliente() {
    }

    public Cliente(String nome, String cpf, String telefone, String email, Endereco endereco) {
        this.nome = nome;
        this.cpf = cpf;
        this.telefone = telefone;
        this.email = email;
        aplicarEndereco(endereco);
        this.criadoEm = LocalDateTime.now();
    }

    /** Endereço como valor: os sete campos sempre andam juntos. */
    public record Endereco(String cep, String logradouro, String numero, String complemento,
                           String bairro, String cidade, String uf) {
    }

    public void atualizarContato(String nome, String telefone, String email, Endereco endereco) {
        this.nome = nome;
        this.telefone = telefone;
        this.email = email;
        aplicarEndereco(endereco);
    }

    /**
     * LGPD: guarda quando o consentimento foi dado. Ao retirar, a data some junto,
     * e o job de retenção (fase 6) deixa de mandar mensagem.
     */
    public void definirConsentimentoWhatsapp(boolean consentiu) {
        if (consentiu && !this.consentimentoWhatsapp) {
            this.consentimentoEm = LocalDateTime.now();
        } else if (!consentiu) {
            this.consentimentoEm = null;
        }
        this.consentimentoWhatsapp = consentiu;
    }

    public void vincularUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    /**
     * LGPD: apaga os dados pessoais e solta a conta de login. A linha continua existindo porque vendas, pedidos e
     * prontuários apontam para ela; sem CPF, telefone e endereço, ninguém mais sabe de quem era.
     */
    public void anonimizar(Long porUsuarioId, LocalDateTime agora) {
        if (isAnonimizado()) {
            throw new RegraNegocioException("este cadastro já foi removido");
        }
        this.nome = NOME_REMOVIDO;
        this.cpf = null;
        this.telefone = null;
        this.email = null;
        aplicarEndereco(new Endereco(null, null, null, null, null, null, null));
        definirConsentimentoWhatsapp(false);
        this.usuario = null;
        this.anonimizadoEm = agora;
        this.anonimizadoPor = porUsuarioId;
    }

    private void aplicarEndereco(Endereco endereco) {
        this.cep = endereco.cep();
        this.logradouro = endereco.logradouro();
        this.numero = endereco.numero();
        this.complemento = endereco.complemento();
        this.bairro = endereco.bairro();
        this.cidade = endereco.cidade();
        this.uf = endereco.uf();
    }

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getNome() { return nome; }
    public String getCpf() { return cpf; }
    public String getTelefone() { return telefone; }
    public String getEmail() { return email; }
    public Endereco getEndereco() { return new Endereco(cep, logradouro, numero, complemento, bairro, cidade, uf); }
    public boolean isConsentimentoWhatsapp() { return consentimentoWhatsapp; }
    public LocalDateTime getConsentimentoEm() { return consentimentoEm; }
    public boolean isAnonimizado() { return anonimizadoEm != null; }
    public LocalDateTime getCriadoEm() { return criadoEm; }

    /** Só para testes unitários. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
