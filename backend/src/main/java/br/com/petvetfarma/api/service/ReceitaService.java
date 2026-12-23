package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.ReceitaBalcaoDTO;
import br.com.petvetfarma.api.mapper.ClinicaMapper;
import br.com.petvetfarma.api.model.PrescricaoItem;
import br.com.petvetfarma.api.repository.PrescricaoItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * O que o balcão vê da clínica (gap P7): as receitas dos pets do cliente, para vender com um toque.
 * Produto, quantidade, posologia e quem receitou. Diagnóstico e anotações ficam de fora.
 */
@Service
public class ReceitaService {

    /** Receita mais antiga que isso não aparece no balcão (o tutor volta à veterinária). */
    static final int DIAS_VALIDADE_NO_BALCAO = 180;

    private final PrescricaoItemRepository prescricaoRepository;
    private final ClienteService clienteService;
    private final ClinicaMapper mapper;
    private final Clock relogio;

    public ReceitaService(PrescricaoItemRepository prescricaoRepository, ClienteService clienteService,
                          ClinicaMapper mapper, Clock relogio) {
        this.prescricaoRepository = prescricaoRepository;
        this.clienteService = clienteService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<ReceitaBalcaoDTO> doCliente(Long clienteId) {
        clienteService.buscarAtivoComPermissao(clienteId);
        List<PrescricaoItem> itens = prescricaoRepository.receitasDoCliente(clienteId,
                LocalDateTime.now(relogio).minusDays(DIAS_VALIDADE_NO_BALCAO));
        Set<Long> vendidas = itens.isEmpty() ? Set.of()
                : prescricaoRepository.jaVendidas(itens.stream().map(PrescricaoItem::getId).toList());
        return itens.stream().map(i -> mapper.paraReceita(i, vendidas.contains(i.getId()))).toList();
    }
}
