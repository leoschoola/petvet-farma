package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Dados públicos da loja: endereço, contato, horário e redes sociais.
 *
 * <p>É uma tabela de uma linha só (id = 1). Poderia ser um arquivo de configuração, mas no banco
 * o dono consegue editar pela tela (fase 1) sem precisar de um novo deploy.</p>
 */
@Entity
@Table(name = "loja")
public class Loja {

    /** Sem @GeneratedValue: a linha única é criada pela migração V1 com id fixo 1. */
    @Id
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 160)
    private String logradouro;

    @Column(nullable = false, length = 20)
    private String numero;

    @Column(nullable = false, length = 80)
    private String bairro;

    @Column(nullable = false, length = 80)
    private String cidade;

    @Column(nullable = false, length = 2)
    private String uf;

    @Column(nullable = false, length = 8)
    private String cep;

    /** Só dígitos, com DDD (ex.: 1158510836). A formatação é papel do front. */
    @Column(nullable = false, length = 13)
    private String telefone;

    /** Só dígitos, com código do país (ex.: 551158510836), pronto para montar o link wa.me. */
    @Column(nullable = false, length = 15)
    private String whatsapp;

    /** Usuário do Instagram, sem @. */
    @Column(nullable = false, length = 60)
    private String instagram;

    @Column(name = "horario_funcionamento", nullable = false, length = 120)
    private String horarioFuncionamento;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    // O JPA exige um construtor sem argumentos para montar a entidade a partir da linha do banco.
    protected Loja() {
    }

    public Loja(Long id, String nome, String logradouro, String numero, String bairro, String cidade, String uf,
                String cep, String telefone, String whatsapp, String instagram, String horarioFuncionamento,
                BigDecimal latitude, BigDecimal longitude) {
        this.id = id;
        this.nome = nome;
        this.logradouro = logradouro;
        this.numero = numero;
        this.bairro = bairro;
        this.cidade = cidade;
        this.uf = uf;
        this.cep = cep;
        this.telefone = telefone;
        this.whatsapp = whatsapp;
        this.instagram = instagram;
        this.horarioFuncionamento = horarioFuncionamento;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getLogradouro() { return logradouro; }
    public String getNumero() { return numero; }
    public String getBairro() { return bairro; }
    public String getCidade() { return cidade; }
    public String getUf() { return uf; }
    public String getCep() { return cep; }
    public String getTelefone() { return telefone; }
    public String getWhatsapp() { return whatsapp; }
    public String getInstagram() { return instagram; }
    public String getHorarioFuncionamento() { return horarioFuncionamento; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
}
