package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.LojaResponseDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.mapper.LojaMapper;
import br.com.petvetfarma.api.repository.LojaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LojaService {

    /** A loja é uma linha única, criada pela migração V1. */
    static final long ID_LOJA = 1L;

    private final LojaRepository lojaRepository;
    private final LojaMapper lojaMapper;

    // Injeção pelo construtor: as dependências ficam explícitas e final, e o teste unitário
    // consegue criar o service com mocks sem subir o Spring.
    public LojaService(LojaRepository lojaRepository, LojaMapper lojaMapper) {
        this.lojaRepository = lojaRepository;
        this.lojaMapper = lojaMapper;
    }

    // readOnly avisa o Hibernate que nada será alterado: ele pula a checagem de mudanças (dirty checking).
    @Transactional(readOnly = true)
    public LojaResponseDTO buscar() {
        return lojaRepository.findById(ID_LOJA)
                .map(lojaMapper::paraResponse)
                .orElseThrow(() -> new RecursoNaoEncontradoException("dados da loja não cadastrados"));
    }
}
