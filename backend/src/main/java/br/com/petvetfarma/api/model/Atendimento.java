package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Um atendimento no prontuário, no formato SOAP. Nasce RASCUNHO (a veterinária vai preenchendo) e,
 * depois de assinado, nunca mais muda: correção é por adendo (Res. CFMV 1.321/2020).
 * {@code versao} é a trava OTIMISTA: se duas abas editam o mesmo rascunho, a segunda a salvar recebe 409
 * em vez de apagar sem aviso o que a primeira escreveu.
 */
@Entity
@Table(name = "atendimento")
public class Atendimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "veterinario_id", nullable = false)
    private Usuario veterinario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoAtendimento tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusAtendimento status = StatusAtendimento.RASCUNHO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "termo_id")
    private TermoConsentimento termo;

    @Column(length = 500)
    private String queixa;

    @Column(columnDefinition = "text")
    private String subjetivo;

    @Column(columnDefinition = "text")
    private String objetivo;

    @Column(name = "peso_kg", precision = 5, scale = 2)
    private BigDecimal pesoKg;

    @Column(precision = 3, scale = 1)
    private BigDecimal temperatura;

    @Column(columnDefinition = "text")
    private String avaliacao;

    @Column(columnDefinition = "text")
    private String plano;

    @Column(name = "proximos_passos", length = 1000)
    private String proximosPassos;

    @Column(name = "iniciado_em", nullable = false)
    private LocalDateTime iniciadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    @Column(name = "assinado_em")
    private LocalDateTime assinadoEm;

    @Column(name = "crmv_assinatura", length = 20)
    private String crmvAssinatura;

    /** Retrato do paciente na assinatura: o documento não muda se o cadastro mudar depois. */
    @Column(name = "paciente_nome", length = 80)
    private String pacienteNome;

    @Column(name = "paciente_descricao", length = 120)
    private String pacienteDescricao;

    @Column(name = "tutor_nome", length = 120)
    private String tutorNome;

    @Version
    @Column(nullable = false)
    private long versao;

    @OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<PrescricaoItem> prescricoes = new ArrayList<>();

    @OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<PedidoExame> exames = new ArrayList<>();

    @OneToMany(mappedBy = "atendimento")
    @OrderBy("id")
    private List<Adendo> adendos = new ArrayList<>();

    protected Atendimento() {
    }

    public Atendimento(Pet pet, Usuario veterinario, TipoAtendimento tipo, LocalDateTime agora) {
        this.pet = pet;
        this.veterinario = veterinario;
        this.tipo = tipo;
        this.iniciadoEm = agora;
        this.atualizadoEm = agora;
    }

    public boolean isRascunho() {
        return status == StatusAtendimento.RASCUNHO;
    }

    private void exigirRascunho() {
        if (!isRascunho()) {
            throw new RegraNegocioException("prontuário assinado não muda: registre um adendo");
        }
    }

    public void preencher(String queixa, String subjetivo, String objetivo, BigDecimal pesoKg, BigDecimal temperatura,
                          String avaliacao, String plano, String proximosPassos, TermoConsentimento termo,
                          LocalDateTime agora) {
        exigirRascunho();
        // Sempre muda: a linha fica "suja", o Hibernate faz o UPDATE ... WHERE versao = ? e a versão sobe,
        // mesmo quando só a receita (outra tabela) mudou.
        this.atualizadoEm = agora;
        this.queixa = queixa;
        this.subjetivo = subjetivo;
        this.objetivo = objetivo;
        this.pesoKg = pesoKg;
        this.temperatura = temperatura;
        this.avaliacao = avaliacao;
        this.plano = plano;
        this.proximosPassos = proximosPassos;
        this.termo = termo;
    }

    /** Troca a receita inteira (a tela manda a lista completa a cada salvamento). */
    public void trocarPrescricoes(List<PrescricaoItem> novas) {
        exigirRascunho();
        prescricoes.clear();
        novas.forEach(p -> p.vincular(this));
        prescricoes.addAll(novas);
    }

    public void trocarExames(List<PedidoExame> novos) {
        exigirRascunho();
        exames.clear();
        novos.forEach(e -> e.vincular(this));
        exames.addAll(novos);
    }

    /**
     * Assinar = fechar o registro. A entidade confere se está completo; quem pode assinar
     * (a autora, com CRMV) e o termo do procedimento o service confere antes.
     */
    public void assinar(String crmv, LocalDateTime agora) {
        exigirRascunho();
        if (vazio(avaliacao) || vazio(plano)) {
            throw new RegraNegocioException("preencha a avaliação e o plano antes de assinar");
        }
        if (vazio(proximosPassos)) {
            throw new RegraNegocioException("preencha os próximos passos: é o que a próxima veterinária vai ler primeiro");
        }
        if (crmv == null || crmv.isBlank()) {
            throw new RegraNegocioException("sem CRMV não há assinatura: peça ao dono para completar seu cadastro");
        }
        this.status = StatusAtendimento.ASSINADO;
        this.crmvAssinatura = crmv;
        this.pacienteNome = pet.getNome();
        this.pacienteDescricao = (pet.getEspecie() == Especie.CAO ? "cão" : "gato") + ", " + pet.getRaca().getNome();
        // Se o tutor excluiu o cadastro com o rascunho aberto, vale o nome guardado naquela hora.
        if (tutorNome == null || !pet.getCliente().isAnonimizado()) {
            this.tutorNome = pet.getCliente().getNome();
        }
        this.assinadoEm = agora;
        this.atualizadoEm = agora;
    }

    private static boolean vazio(String s) {
        return s == null || s.isBlank();
    }

    public Long getId() { return id; }
    public Pet getPet() { return pet; }
    public Usuario getVeterinario() { return veterinario; }
    public TipoAtendimento getTipo() { return tipo; }
    public StatusAtendimento getStatus() { return status; }
    public TermoConsentimento getTermo() { return termo; }
    public String getQueixa() { return queixa; }
    public String getSubjetivo() { return subjetivo; }
    public String getObjetivo() { return objetivo; }
    public BigDecimal getPesoKg() { return pesoKg; }
    public BigDecimal getTemperatura() { return temperatura; }
    public String getAvaliacao() { return avaliacao; }
    public String getPlano() { return plano; }
    public String getProximosPassos() { return proximosPassos; }
    public LocalDateTime getIniciadoEm() { return iniciadoEm; }
    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
    public LocalDateTime getAssinadoEm() { return assinadoEm; }
    public String getCrmvAssinatura() { return crmvAssinatura; }
    public String getPacienteNome() { return pacienteNome; }
    public String getPacienteDescricao() { return pacienteDescricao; }
    public String getTutorNome() { return tutorNome; }
    public long getVersao() { return versao; }
    public List<PrescricaoItem> getPrescricoes() { return Collections.unmodifiableList(prescricoes); }
    public List<PedidoExame> getExames() { return Collections.unmodifiableList(exames); }
    public List<Adendo> getAdendos() { return Collections.unmodifiableList(adendos); }
}
