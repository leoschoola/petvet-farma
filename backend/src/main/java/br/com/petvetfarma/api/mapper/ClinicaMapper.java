package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.AdendoDTO;
import br.com.petvetfarma.api.dto.AtendimentoDTO;
import br.com.petvetfarma.api.dto.AtendimentoResumoDTO;
import br.com.petvetfarma.api.dto.ExameDonoDTO;
import br.com.petvetfarma.api.dto.ExamePedidoDTO;
import br.com.petvetfarma.api.dto.ExameTipoDTO;
import br.com.petvetfarma.api.dto.FichaClinicaDTO;
import br.com.petvetfarma.api.dto.ParceiroDTO;
import br.com.petvetfarma.api.dto.PetClinicaDTO;
import br.com.petvetfarma.api.dto.PrescricaoDTO;
import br.com.petvetfarma.api.dto.ReceitaBalcaoDTO;
import br.com.petvetfarma.api.dto.TermoDTO;
import br.com.petvetfarma.api.dto.VacinaDTO;
import br.com.petvetfarma.api.dto.VacinaProximaDTO;
import br.com.petvetfarma.api.model.Adendo;
import br.com.petvetfarma.api.model.Atendimento;
import br.com.petvetfarma.api.model.ExameTipo;
import br.com.petvetfarma.api.model.FichaClinica;
import br.com.petvetfarma.api.model.ParceiroExame;
import br.com.petvetfarma.api.model.PedidoExame;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.PrescricaoItem;
import br.com.petvetfarma.api.model.TermoConsentimento;
import br.com.petvetfarma.api.model.VacinaAplicada;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Entidades da clínica → DTOs. Cada método decide o que sai; a entidade nunca sai pela API. */
@Component
public class ClinicaMapper {

    public PetClinicaDTO paraPet(Pet p) {
        return new PetClinicaDTO(p.getId(), p.getNome(), p.getEspecie(), p.getRaca().getNome(), p.getSexo(),
                p.getDataNascimento(), p.isCastrado(), p.getCliente().getId(), p.getCliente().getNome(),
                p.getCliente().getTelefone(), p.isAtivo());
    }

    public FichaClinicaDTO paraFicha(FichaClinica f) {
        if (f == null) {
            return new FichaClinicaDTO(null, null, null, null, null, null, null);
        }
        return new FichaClinicaDTO(f.getAlergias(), f.getProblemasAtivos(), f.getUsoContinuo(), f.getPendencias(),
                f.getAtualizadoPor().getNome(), f.getAtualizadoEm(), f.getVersao());
    }

    public AtendimentoResumoDTO paraResumo(Atendimento a) {
        return new AtendimentoResumoDTO(a.getId(), a.getPet().getId(), a.getPet().getNome(), a.getPet().getCliente().getNome(),
                a.getTipo(), a.getStatus(), a.getVeterinario().getNome(), a.getQueixa(), a.getIniciadoEm(), a.getAssinadoEm(),
                a.getTermo() == null ? null : a.getTermo().getId());
    }

    public AtendimentoDTO paraAtendimento(Atendimento a, boolean podeEditar) {
        return new AtendimentoDTO(a.getId(), a.getVersao(), a.getTipo(), a.getStatus(), paraPet(a.getPet()),
                a.getVeterinario().getNome(), a.getCrmvAssinatura(), a.getTermo() == null ? null : paraTermo(a.getTermo()),
                a.getQueixa(), a.getSubjetivo(), a.getObjetivo(), a.getPesoKg(), a.getTemperatura(), a.getAvaliacao(),
                a.getPlano(), a.getProximosPassos(), a.getIniciadoEm(), a.getAssinadoEm(),
                a.getPrescricoes().stream().map(this::paraPrescricao).toList(),
                a.getExames().stream().map(this::paraExamePedido).toList(),
                a.getAdendos().stream().map(this::paraAdendo).toList(), podeEditar);
    }

    public PrescricaoDTO paraPrescricao(PrescricaoItem p) {
        return new PrescricaoDTO(p.getId(), p.getProduto().getId(), p.getProdutoNome(), p.getProduto().getTipoVenda(),
                p.getProduto().isControlado(), p.getQuantidade(), p.getPosologia(), p.getNumeroNotificacao());
    }

    public ExamePedidoDTO paraExamePedido(PedidoExame e) {
        return new ExamePedidoDTO(e.getId(), e.getExameTipo().getId(), e.getExameTipo().getNome(),
                e.getParceiroIndicado().getId(), e.getParceiroIndicado().getNome(), e.getValorCobrado());
    }

    public AdendoDTO paraAdendo(Adendo a) {
        return new AdendoDTO(a.getId(), a.getTexto(), a.getAutor().getNome(), a.getCrmv(), a.getCriadoEm());
    }

    public VacinaDTO paraVacina(VacinaAplicada v, boolean vigente, String motivoAnulacao) {
        return new VacinaDTO(v.getId(), v.getTipo(), v.getTipo().getNome(), v.getAplicadaEm(), v.getProximaDose(),
                v.getLote(), v.isNaLoja(), v.getRegistradoPor().getNome(), vigente, motivoAnulacao);
    }

    public VacinaProximaDTO paraProxima(VacinaAplicada v, LocalDate hoje) {
        Pet p = v.getPet();
        return new VacinaProximaDTO(v.getId(), p.getId(), p.getNome(), p.getCliente().getNome(), p.getCliente().getTelefone(),
                v.getTipo(), v.getTipo().getNome(), v.getProximaDose(), v.getProximaDose().isBefore(hoje));
    }

    public TermoDTO paraTermo(TermoConsentimento t) {
        return new TermoDTO(t.getId(), t.getPet().getId(), t.getPet().getNome(), t.getPet().getCliente().getNome(),
                t.getTipo(), t.getProcedimento(), t.getRiscos(), t.getStatus(), t.getResponsavelNome(), t.getTestemunha1(),
                t.getTestemunha2(), t.getRegistradoPor().getNome(), t.getRegistradoEm());
    }

    public ExameTipoDTO paraExameTipo(ExameTipo t) {
        return new ExameTipoDTO(t.getId(), t.getNome(), t.getPreco());
    }

    public ParceiroDTO paraParceiro(ParceiroExame p) {
        return new ParceiroDTO(p.getId(), p.getNome(), p.getTelefone());
    }

    public ExameDonoDTO paraExameDono(PedidoExame e) {
        return new ExameDonoDTO(e.getId(), e.getExameTipo().getNome(), e.getAtendimento().getPet().getNome(),
                e.getAtendimento().getAssinadoEm(), e.getStatus(), e.getParceiroIndicado().getId(),
                e.getParceiroIndicado().getNome(), e.getParceiro() == null ? null : e.getParceiro().getNome(),
                e.getValorCobrado(), e.getCusto(), e.getMargem());
    }

    public ReceitaBalcaoDTO paraReceita(PrescricaoItem p, boolean vendida) {
        Atendimento a = p.getAtendimento();
        return new ReceitaBalcaoDTO(p.getId(), a.getPet().getId(), a.getPet().getNome(), p.getProduto().getId(),
                p.getProdutoNome(), p.getProduto().getTipoVenda(), p.getProduto().getPreco(), p.getProduto().isControlado(),
                p.getQuantidade(), p.getPosologia(), p.getNumeroNotificacao(), a.getVeterinario().getNome(),
                a.getAssinadoEm(), vendida);
    }
}
