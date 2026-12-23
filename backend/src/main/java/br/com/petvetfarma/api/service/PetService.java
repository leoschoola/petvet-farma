package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.PetRequestDTO;
import br.com.petvetfarma.api.dto.PetResponseDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.PetMapper;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.Raca;
import br.com.petvetfarma.api.repository.PetRepository;
import br.com.petvetfarma.api.repository.RacaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class PetService {

    /** Gatos e cães passam de 20 anos às vezes; 35 pega erro de digitação (ex.: 1925 em vez de 2025). */
    static final int IDADE_MAXIMA_ANOS = 35;

    private final PetRepository petRepository;
    private final RacaRepository racaRepository;
    private final ClienteService clienteService;
    private final PetMapper petMapper;
    private final Clock relogio;

    public PetService(PetRepository petRepository, RacaRepository racaRepository, ClienteService clienteService,
                      PetMapper petMapper, Clock relogio) {
        this.petRepository = petRepository;
        this.racaRepository = racaRepository;
        this.clienteService = clienteService;
        this.petMapper = petMapper;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<PetResponseDTO> listarDoCliente(Long clienteId) {
        Cliente cliente = clienteService.buscarAtivoComPermissao(clienteId);
        return petRepository.findByClienteIdAndAtivoTrueOrderByNomeAsc(cliente.getId()).stream()
                .map(petMapper::paraResponse)
                .toList();
    }

    @Transactional
    public PetResponseDTO cadastrar(Long clienteId, PetRequestDTO dto) {
        clienteService.travar(clienteId); // pet novo não entra num cadastro que está sendo excluído
        Cliente cliente = clienteService.buscarAtivoComPermissao(clienteId);
        Raca raca = buscarRaca(dto.racaId());
        validarNascimento(dto.dataNascimento());
        Pet pet = new Pet(cliente, dto.nome().trim(), raca, dto.sexo(), dto.dataNascimento(), Boolean.TRUE.equals(dto.castrado()));
        return petMapper.paraResponse(petRepository.save(pet));
    }

    @Transactional(readOnly = true)
    public PetResponseDTO buscar(Long petId) {
        return petMapper.paraResponse(buscarComPermissao(petId));
    }

    @Transactional
    public PetResponseDTO atualizar(Long petId, PetRequestDTO dto) {
        Pet pet = buscarComPermissao(petId);
        Raca raca = buscarRaca(dto.racaId());
        if (raca.getEspecie() != pet.getEspecie()) {
            throw new RegraNegocioException("a raça precisa ser da mesma espécie do pet");
        }
        validarNascimento(dto.dataNascimento());
        pet.atualizar(dto.nome().trim(), raca, dto.sexo(), dto.dataNascimento(), Boolean.TRUE.equals(dto.castrado()));
        return petMapper.paraResponse(pet);
    }

    /** Não apaga a linha: o histórico clínico do pet precisa continuar existindo. */
    @Transactional
    public void desativar(Long petId) {
        buscarComPermissao(petId).desativar();
    }

    private Pet buscarComPermissao(Long petId) {
        Pet pet = petRepository.findById(petId)
                .filter(Pet::isAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("pet não encontrado"));
        // Reaproveita a regra de posse do cliente: "o pet é seu?" = "o tutor é você?".
        clienteService.buscarComPermissao(pet.getCliente().getId());
        return pet;
    }

    private Raca buscarRaca(Long racaId) {
        return racaRepository.findById(racaId)
                .orElseThrow(() -> new RegraNegocioException("raça não encontrada"));
    }

    private void validarNascimento(LocalDate nascimento) {
        if (nascimento.isBefore(LocalDate.now(relogio).minusYears(IDADE_MAXIMA_ANOS))) {
            throw new RegraNegocioException("a data de nascimento é antiga demais, confira o ano");
        }
    }
}
