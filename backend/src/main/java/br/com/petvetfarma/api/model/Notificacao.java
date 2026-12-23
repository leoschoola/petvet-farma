package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Aviso para uma pessoa dentro do app (ex.: "seu pedido saiu para entrega"). */
@Entity
@Table(name = "notificacao")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 300)
    private String texto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Column(nullable = false)
    private boolean lida;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected Notificacao() {
    }

    public Notificacao(Usuario usuario, String texto, Pedido pedido, LocalDateTime criadoEm) {
        this.usuario = usuario;
        this.texto = texto;
        this.pedido = pedido;
        this.criadoEm = criadoEm;
    }

    public void marcarLida() {
        this.lida = true;
    }

    public Long getId() { return id; }
    public String getTexto() { return texto; }
    public Pedido getPedido() { return pedido; }
    public boolean isLida() { return lida; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
}
