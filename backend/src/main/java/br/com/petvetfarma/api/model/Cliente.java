package br.com.petvetfarma.api.model;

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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY: o usuário só é buscado no banco se alguém chamar getUsuario().
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 11, unique = true)
    private String cpf;

    @Column(nullable = false, length = 11)
    private String telefone;

    @Column(length = 160)
    private String email;

    @Column(nullable = false, length = 8)
    private String cep;

    @Column(nullable = false, length = 160)
    private String logradouro;

    @Column(nullable = false, length = 20)
    private String numero;

    @Column(length = 80)
    private String complemento;

    @Column(nullable = false, length = 80)
    private String bairro;

    @Column(nullable = false, length = 80)
    private String cidade;

    @Column(nullable = false, length = 2)
    private String uf;

    @Column(name = "consentimento_whatsapp", nullable = false)
    private boolean consentimentoWhatsapp;

    @Column(name = "consentimento_em")
    private LocalDateTime consentimentoEm;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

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
    public LocalDateTime getCriadoEm() { return criadoEm; }

    /** Só para testes unitários. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
