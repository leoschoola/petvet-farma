package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.TaxaCartaoDTO;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.VendaMapper;
import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.TaxaCartao;
import br.com.petvetfarma.api.repository.TaxaCartaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Taxas da maquininha. Só o dono chega aqui (o controller confere o perfil). */
@Service
public class TaxaCartaoService {

    private final TaxaCartaoRepository repository;
    private final VendaMapper mapper;

    public TaxaCartaoService(TaxaCartaoRepository repository, VendaMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<TaxaCartaoDTO> listar() {
        return repository.findAllByOrderByFormaDescParcelasAsc().stream().map(mapper::paraDto).toList();
    }

    /** Cria ou altera as taxas enviadas; as que não vierem ficam como estão. */
    @Transactional
    public List<TaxaCartaoDTO> atualizar(List<TaxaCartaoDTO> taxas) {
        Set<String> vistas = new HashSet<>();
        for (TaxaCartaoDTO dto : taxas) {
            if (!dto.forma().isCartao()) {
                throw new RegraNegocioException("taxa só existe para DEBITO ou CREDITO");
            }
            if (dto.forma() == FormaPagamento.DEBITO && dto.parcelas() != 1) {
                throw new RegraNegocioException("débito tem só 1 parcela");
            }
            if (!vistas.add(dto.forma() + "-" + dto.parcelas())) {
                throw new RegraNegocioException("taxa repetida: " + dto.forma() + " em " + dto.parcelas() + "x");
            }
            repository.findByFormaAndParcelas(dto.forma(), dto.parcelas().shortValue()).ifPresentOrElse(
                    t -> t.alterarPercentual(dto.percentual()),
                    () -> repository.save(new TaxaCartao(dto.forma(), dto.parcelas(), dto.percentual())));
        }
        return listar();
    }

    /** Percentual que a maquininha cobra nesta venda. Dinheiro e Pix: zero. */
    @Transactional(readOnly = true)
    public BigDecimal percentualPara(FormaPagamento forma, int parcelas) {
        if (!forma.isCartao()) {
            return BigDecimal.ZERO.setScale(2);
        }
        return repository.findByFormaAndParcelas(forma, (short) parcelas)
                .map(TaxaCartao::getPercentual)
                .orElse(BigDecimal.ZERO.setScale(2));
    }
}
