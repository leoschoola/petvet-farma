package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.LojaFixture;
import br.com.petvetfarma.api.dto.LojaResponseDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.mapper.LojaMapper;
import br.com.petvetfarma.api.repository.LojaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Teste unitário do service: o repositório é um mock do Mockito, então testamos só a regra
 * ("achou → DTO; não achou → 404") sem banco nenhum.
 */
@ExtendWith(MockitoExtension.class)
class LojaServiceTest {

    @Mock
    private LojaRepository lojaRepository;

    private LojaService lojaService;

    @BeforeEach
    void criarService() {
        // O mapper é real: ele é simples e testar com ele deixa o teste mais próximo do uso.
        lojaService = new LojaService(lojaRepository, new LojaMapper());
    }

    @Test
    void devolveOsDadosDaLojaQuandoExistem() {
        when(lojaRepository.findById(LojaService.ID_LOJA)).thenReturn(Optional.of(LojaFixture.lojaPadrao()));

        LojaResponseDTO loja = lojaService.buscar();

        assertThat(loja.nome()).isEqualTo("PetVet Farma");
        assertThat(loja.links().whatsapp()).endsWith("551158510836");
    }

    @Test
    void lancaNaoEncontradoQuandoALojaNaoFoiCadastrada() {
        when(lojaRepository.findById(LojaService.ID_LOJA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> lojaService.buscar())
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("dados da loja não cadastrados");
    }
}
