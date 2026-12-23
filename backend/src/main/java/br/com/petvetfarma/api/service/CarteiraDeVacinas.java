package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.VacinaDTO;
import br.com.petvetfarma.api.mapper.ClinicaMapper;
import br.com.petvetfarma.api.model.VacinaAnulacao;
import br.com.petvetfarma.api.model.VacinaAplicada;
import br.com.petvetfarma.api.repository.VacinaAnulacaoRepository;
import br.com.petvetfarma.api.repository.VacinaRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Monta a carteira de um pet, marcando a dose vigente de cada grupo e as anuladas. Quem pode ver, o service decide. */
@Component
public class CarteiraDeVacinas {

    private final VacinaRepository vacinaRepository;
    private final VacinaAnulacaoRepository anulacaoRepository;
    private final ClinicaMapper mapper;

    public CarteiraDeVacinas(VacinaRepository vacinaRepository, VacinaAnulacaoRepository anulacaoRepository,
                             ClinicaMapper mapper) {
        this.vacinaRepository = vacinaRepository;
        this.anulacaoRepository = anulacaoRepository;
        this.mapper = mapper;
    }

    /** Da mais nova para a mais velha. As anuladas só interessam à veterinária. */
    List<VacinaDTO> doPet(Long petId, boolean comAnuladas) {
        Map<Long, String> anuladas = anulacaoRepository.doPet(petId).stream()
                .collect(Collectors.toMap(VacinaAnulacao::getId, VacinaAnulacao::getMotivo));
        Set<String> gruposVistos = new HashSet<>();
        List<VacinaDTO> carteira = new ArrayList<>();
        for (VacinaAplicada v : vacinaRepository.findByPetIdOrderByAplicadaEmDescIdDesc(petId)) {
            String motivo = anuladas.get(v.getId());
            if (motivo == null) {
                carteira.add(mapper.paraVacina(v, gruposVistos.add(v.getTipo().getGrupo()), null));
            } else if (comAnuladas) {
                carteira.add(mapper.paraVacina(v, false, motivo));
            }
        }
        return carteira;
    }
}
