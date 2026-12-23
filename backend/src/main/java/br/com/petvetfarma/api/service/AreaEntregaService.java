package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AreaEntregaDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.repository.AreaEntregaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** O dono ajusta onde a loja entrega. Pedido já feito não muda: ele guarda o próprio endereço. */
@Service
public class AreaEntregaService {

    private final AreaEntregaRepository repository;

    public AreaEntregaService(AreaEntregaRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<AreaEntregaDTO> listar() {
        return repository.listar();
    }

    @Transactional
    public AreaEntregaDTO salvar(String prefixo, String regiao) {
        if (!prefixo.matches("[0-9]{5}")) {
            throw new RegraNegocioException("informe os 5 primeiros números do CEP");
        }
        repository.salvar(prefixo, regiao.trim());
        return new AreaEntregaDTO(prefixo, regiao.trim());
    }

    @Transactional
    public void apagar(String prefixo) {
        if (!repository.apagar(prefixo)) {
            throw new RecursoNaoEncontradoException("área de entrega não encontrada");
        }
    }
}
