package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/** Quem faz login: a equipe da loja e os clientes que usam o app. */
@Entity
@Table(name = "usuario")
public class Usuario {

    // IDENTITY: o banco gera o id (BIGSERIAL) no INSERT.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    /** Nunca a senha: só o hash BCrypt, que não dá para reverter. */
    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    // STRING grava "DONO", "CLIENTE"... Com ORDINAL gravaria 0, 1, 2, e reordenar o enum
    // trocaria o perfil de todo mundo no banco.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Perfil perfil;

    @Column(length = 20)
    private String crmv;

    @Column(nullable = false)
    private boolean ativo = true;

    /** Vai dentro do token. Mudou, os tokens emitidos antes deixam de valer. */
    @Column(name = "credencial_versao", nullable = false)
    private int credencialVersao;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected Usuario() {
    }

    public Usuario(String nome, String email, String senhaHash, Perfil perfil, String crmv) {
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.crmv = crmv;
        this.criadoEm = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getSenhaHash() { return senhaHash; }
    public Perfil getPerfil() { return perfil; }
    public String getCrmv() { return crmv; }
    public boolean isAtivo() { return ativo; }
    public int getCredencialVersao() { return credencialVersao; }
    public LocalDateTime getCriadoEm() { return criadoEm; }

    /** Desativar também invalida os tokens: reativar a conta depois não ressuscita uma sessão antiga. */
    public void setAtivo(boolean ativo) {
        if (this.ativo && !ativo) {
            this.credencialVersao++;
        }
        this.ativo = ativo;
    }

    public void trocarSenha(String novoHash) {
        this.senhaHash = novoHash;
        this.credencialVersao++;
    }

    /**
     * O email fica com um domínio que não existe (.invalid é reservado para isso) e um código sorteado: se desse para
     * adivinhar, alguém poderia se cadastrar com ele antes e impedir a exclusão. Nenhum hash combina com "!".
     */
    public void anonimizar() {
        this.nome = Cliente.NOME_REMOVIDO;
        this.email = "removido-" + UUID.randomUUID() + "@anonimizado.invalid";
        trocarSenha("!");
        setAtivo(false);
    }

    /** Só para testes unitários, onde não há banco para gerar o id. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
