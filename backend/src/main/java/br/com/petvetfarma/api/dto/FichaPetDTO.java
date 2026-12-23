package br.com.petvetfarma.api.dto;

import java.util.List;

/** Tudo da ficha do pet numa resposta só, para a tela da veterinária. */
public record FichaPetDTO(
        PetClinicaDTO pet, FichaClinicaDTO alertas, List<AtendimentoResumoDTO> atendimentos, List<VacinaDTO> vacinas,
        List<TermoDTO> termos
) {
}
