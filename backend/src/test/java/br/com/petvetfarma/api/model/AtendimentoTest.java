package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras do prontuário sem banco e sem Spring: a entidade se defende sozinha. */
class AtendimentoTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 23, 10, 0);

    private static Pet pet() {
        Cliente tutor = new Cliente("Ana", "12345678909", "11900000000", null,
                new Cliente.Endereco("05815000", "Rua A", "1", null, "Bairro", "São Paulo", "SP"));
        return new Pet(tutor, "Thor", new Raca(1L, Especie.CAO, "Beagle"), Sexo.MACHO, LocalDate.of(2020, 1, 1), true);
    }

    private static Atendimento rascunho(String avaliacao, String plano, String proximos) {
        Atendimento a = new Atendimento(pet(), null, TipoAtendimento.CONSULTA, AGORA);
        a.preencher("queixa", null, null, null, null, avaliacao, plano, proximos, null, AGORA);
        return a;
    }

    @Test
    void assinarExigeAvaliacaoPlanoProximosPassosECrmv() {
        assertThatThrownBy(() -> rascunho(null, "plano", "x").assinar("CRMV-SP 1", AGORA))
                .isInstanceOf(RegraNegocioException.class).hasMessageContaining("avaliação e o plano");
        assertThatThrownBy(() -> rascunho("a", "p", " ").assinar("CRMV-SP 1", AGORA)).hasMessageContaining("próximos passos");
        assertThatThrownBy(() -> rascunho("a", "p", "x").assinar(null, AGORA)).hasMessageContaining("sem CRMV");
    }

    @Test
    void assinadoGuardaCrmvEHoraENaoMudaMais() {
        Atendimento a = rascunho("a", "p", "x");
        a.assinar("CRMV-SP 1", AGORA.plusMinutes(30));
        assertThat(a.getStatus()).isEqualTo(StatusAtendimento.ASSINADO);
        assertThat(a.getCrmvAssinatura()).isEqualTo("CRMV-SP 1");
        assertThat(a.getAssinadoEm()).isEqualTo(AGORA.plusMinutes(30));
        assertThat(a.getPacienteNome() + ", " + a.getPacienteDescricao() + ", " + a.getTutorNome())
                .isEqualTo("Thor, cão, Beagle, Ana");
        String erro = "prontuário assinado não muda: registre um adendo";
        assertThatThrownBy(() -> a.preencher("outra", null, null, null, null, null, null, null, null, AGORA)).hasMessage(erro);
        assertThatThrownBy(() -> a.trocarPrescricoes(List.of())).hasMessage(erro);
        assertThatThrownBy(() -> a.trocarExames(List.of())).hasMessage(erro);
        assertThatThrownBy(() -> a.assinar("CRMV-SP 1", AGORA)).hasMessage(erro);
    }

    @Test
    void vacinaServeSoParaAEspecieCerta() {
        assertThat(TipoVacina.V10.serve(Especie.CAO)).isTrue();
        assertThat(TipoVacina.V10.serve(Especie.GATO)).isFalse();
        assertThat(TipoVacina.V4.serve(Especie.GATO)).isTrue();
        assertThat(TipoVacina.ANTIRRABICA.serve(Especie.CAO)).isTrue();
        assertThat(TipoVacina.ANTIRRABICA.serve(Especie.GATO)).isTrue();
    }

    @Test
    void soCirurgiaEEutanasiaExigemTermo() {
        assertThat(TipoAtendimento.CONSULTA.termoExigido()).isNull();
        assertThat(TipoAtendimento.CIRURGIA.termoExigido()).isEqualTo(TipoTermo.CIRURGIA);
        assertThat(TipoAtendimento.EUTANASIA.termoExigido()).isEqualTo(TipoTermo.EUTANASIA);
    }
}
