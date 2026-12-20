package br.com.petvetfarma.api.validacao;

import br.com.petvetfarma.api.CpfFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentosTest {

    @ParameterizedTest
    @ValueSource(strings = {"123.456.789-09", "12345678909", "529.982.247-25"})
    void aceitaCpfComDigitosVerificadoresCorretos(String cpf) {
        assertThat(Documentos.cpfValido(cpf)).isTrue();
    }

    // @ParameterizedTest roda o mesmo teste com cada valor: um teste, vários casos.
    @ParameterizedTest
    @ValueSource(strings = {"123.456.789-00", "111.111.111-11", "000.000.000-00", "1234567890", "abc"})
    void recusaCpfInvalido(String cpf) {
        assertThat(Documentos.cpfValido(cpf)).isFalse();
    }

    @Test
    void cpfGeradoPeloFixtureEValido() {
        assertThat(Documentos.cpfValido(CpfFixture.novo())).isTrue();
    }

    @Test
    void apenasDigitosTiraFormatacao() {
        assertThat(Documentos.apenasDigitos("(11) 5851-0836")).isEqualTo("1158510836");
        assertThat(Documentos.apenasDigitos(null)).isNull();
    }

    @Test
    void gtinAceitaCodigosComDigitoVerificadorCerto() {
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido("7891000000014")).isTrue(); // EAN-13
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido("96385074")).isTrue();      // EAN-8
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido("036000291452")).isTrue();  // UPC-12
    }

    @Test
    void gtinRecusaDigitoErradoTamanhoErradoELetras() {
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido("7891000000015")).isFalse();
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido("789100000001")).isFalse();
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido("78910000000A4")).isFalse();
        org.assertj.core.api.Assertions.assertThat(Documentos.gtinValido(null)).isFalse();
    }
}
