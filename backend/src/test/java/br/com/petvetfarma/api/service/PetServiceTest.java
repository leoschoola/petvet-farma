package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.EnderecoDTO;
import br.com.petvetfarma.api.dto.PetRequestDTO;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClienteMapper;
import br.com.petvetfarma.api.mapper.PetMapper;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.Raca;
import br.com.petvetfarma.api.model.Sexo;
import br.com.petvetfarma.api.repository.PetRepository;
import br.com.petvetfarma.api.repository.RacaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PetServiceTest {

    @Mock private PetRepository petRepository;
    @Mock private RacaRepository racaRepository;
    @Mock private ClienteService clienteService;

    // Relógio fixo: o teste dá o mesmo resultado em qualquer dia.
    private final Clock relogio = Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private PetService service;
    private Cliente cliente;

    private final Raca labrador = new Raca(1L, Especie.CAO, "Labrador Retriever");
    private final Raca siames = new Raca(2L, Especie.GATO, "Siamês");

    @BeforeEach
    void criar() {
        service = new PetService(petRepository, racaRepository, clienteService, new PetMapper(), relogio);
        cliente = new Cliente("Ana", "12345678909", "11900000001", null,
                new ClienteMapper().paraEndereco(new EnderecoDTO("05815000", "Rua", "1", null, "B", "SP", "SP")));
        cliente.definirIdParaTeste(10L);
    }

    @Test
    void especieDoPetVemDaRaca() {
        when(clienteService.buscarAtivoComPermissao(10L)).thenReturn(cliente);
        when(racaRepository.findById(2L)).thenReturn(Optional.of(siames));
        when(petRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var pet = service.cadastrar(10L,
                new PetRequestDTO("Mia", 2L, Sexo.FEMEA, LocalDate.of(2024, 1, 1), false));

        assertThat(pet.especie()).isEqualTo(Especie.GATO);
    }

    @Test
    void nascimentoAntigoDemaisEhRecusado() {
        when(clienteService.buscarAtivoComPermissao(10L)).thenReturn(cliente);
        when(racaRepository.findById(1L)).thenReturn(Optional.of(labrador));

        assertThatThrownBy(() -> service.cadastrar(10L,
                new PetRequestDTO("Thor", 1L, Sexo.MACHO, LocalDate.of(1925, 1, 1), false)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("a data de nascimento é antiga demais, confira o ano");
    }

    @Test
    void naoTrocaCaoPorGatoNaEdicao() {
        Pet thor = new Pet(cliente, "Thor", labrador, Sexo.MACHO, LocalDate.of(2021, 3, 10), true);
        thor.definirIdParaTeste(5L);
        when(petRepository.findById(5L)).thenReturn(Optional.of(thor));
        when(racaRepository.findById(2L)).thenReturn(Optional.of(siames));

        assertThatThrownBy(() -> service.atualizar(5L,
                new PetRequestDTO("Thor", 2L, Sexo.MACHO, LocalDate.of(2021, 3, 10), true)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("a raça precisa ser da mesma espécie do pet");
    }

    @Test
    void racaInexistenteEhRecusada() {
        when(clienteService.buscarAtivoComPermissao(10L)).thenReturn(cliente);
        when(racaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cadastrar(10L,
                new PetRequestDTO("Rex", 99L, Sexo.MACHO, LocalDate.of(2022, 1, 1), false)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("raça não encontrada");
    }
}
