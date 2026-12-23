package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusAtendimento;
import br.com.petvetfarma.api.model.TipoAtendimento;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** O atendimento completo (SOAP). Só veterinária, ou o tutor depois de assinado.
 * {@code podeEditar}: rascunho aberto por quem está logado. */
public record AtendimentoDTO(
        Long id, long versao, TipoAtendimento tipo, StatusAtendimento status, PetClinicaDTO pet, String veterinaria,
        String crmv, TermoDTO termo, String queixa, String subjetivo, String objetivo, BigDecimal pesoKg,
        BigDecimal temperatura, String avaliacao, String plano, String proximosPassos, LocalDateTime iniciadoEm,
        LocalDateTime assinadoEm, List<PrescricaoDTO> prescricoes, List<ExamePedidoDTO> exames, List<AdendoDTO> adendos,
        boolean podeEditar
) {
}
