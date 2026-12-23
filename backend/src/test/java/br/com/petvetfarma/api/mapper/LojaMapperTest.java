package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.LojaFixture;
import br.com.petvetfarma.api.dto.LojaResponseDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário puro: sem Spring, sem banco. Roda em milissegundos. */
class LojaMapperTest {

    private final LojaMapper mapper = new LojaMapper();

    @Test
    void montaOsLinksDeContatoAPartirDosDadosDaLoja() {
        LojaResponseDTO dto = mapper.paraResponse(LojaFixture.lojaPadrao());

        assertThat(dto.links().whatsapp()).isEqualTo("https://wa.me/551158510836");
        assertThat(dto.links().instagram()).isEqualTo("https://www.instagram.com/petvetfarma/");
        assertThat(dto.links().mapa())
                .startsWith("https://www.google.com/maps/search/?api=1&query=")
                .contains("Rua+Jos%C3%A9+Barros+Magaldi%2C+15");
    }

    @Test
    void copiaEnderecoEContatoSemAlterar() {
        LojaResponseDTO dto = mapper.paraResponse(LojaFixture.lojaPadrao());

        assertThat(dto.nome()).isEqualTo("PetVet Farma");
        assertThat(dto.endereco().cep()).isEqualTo("05815000");
        assertThat(dto.endereco().bairro()).isEqualTo("Jardim São João");
        assertThat(dto.telefone()).isEqualTo("1158510836");
        assertThat(dto.horarioFuncionamento()).isEqualTo("Segunda a sábado, das 9h às 19h");
    }
}
