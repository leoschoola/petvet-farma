package br.com.petvetfarma.api.model;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A foto fica numa tabela à parte: listar produtos não carrega megabytes de imagem. */
@Entity
@Table(name = "produto_imagem")
public class ProdutoImagem {

    @Id
    @Column(name = "produto_id")
    private Long produtoId;

    @Column(nullable = false, length = 20)
    private String tipo;

    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false)
    private byte[] conteudo;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    protected ProdutoImagem() {
    }

    public ProdutoImagem(Long produtoId, String tipo, byte[] conteudo) {
        this.produtoId = produtoId;
        trocar(tipo, conteudo);
    }

    public void trocar(String tipo, byte[] conteudo) {
        this.tipo = tipo;
        this.conteudo = conteudo;
        this.atualizadoEm = LocalDateTime.now();
    }

    public Long getProdutoId() { return produtoId; }
    public String getTipo() { return tipo; }
    public byte[] getConteudo() { return conteudo; }
    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
}
