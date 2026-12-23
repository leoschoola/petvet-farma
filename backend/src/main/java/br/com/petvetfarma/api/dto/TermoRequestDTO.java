package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusTermo;
import br.com.petvetfarma.api.model.TipoTermo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Termo de consentimento. Na recusa, as duas testemunhas são obrigatórias. */
public record TermoRequestDTO(
        @NotNull(message = "escolha o tipo de termo") TipoTermo tipo,
        @NotBlank(message = "descreva o procedimento") @Size(max = 200) String procedimento,
        @NotBlank(message = "descreva os riscos explicados ao tutor") @Size(max = 2000) String riscos,
        @NotNull(message = "informe se o tutor assinou ou recusou") StatusTermo status,
        @NotBlank(message = "informe quem assinou pelo pet") @Size(max = 120) String responsavelNome,
        @Size(max = 120) String testemunha1,
        @Size(max = 120) String testemunha2
) {
}
