package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.RacaResponseDTO;
import br.com.petvetfarma.api.mapper.PetMapper;
import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.repository.RacaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RacaService {

    private final RacaRepository racaRepository;
    private final PetMapper petMapper;

    public RacaService(RacaRepository racaRepository, PetMapper petMapper) {
        this.racaRepository = racaRepository;
        this.petMapper = petMapper;
    }

    @Transactional(readOnly = true)
    public List<RacaResponseDTO> listar(Especie especie) {
        return racaRepository.findByEspecieOrderByNomeAsc(especie).stream()
                .map(petMapper::paraResponse)
                .toList();
    }
}
