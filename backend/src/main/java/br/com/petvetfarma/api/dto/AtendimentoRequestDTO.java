package br.com.petvetfarma.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/** Salvar o rascunho. {@code versao} é a que a tela leu: se outra aba salvou antes, a API responde 409.
 * Receita e exames vêm sempre completos (a lista substitui a anterior). */
public record AtendimentoRequestDTO(
        @NotNull(message = "versão do rascunho ausente: recarregue a página") Long versao,
        @Size(max = 500) String queixa,
        @Size(max = 5000) String subjetivo,
        @Size(max = 5000) String objetivo,
        @DecimalMin(value = "0.01", message = "o peso precisa ser maior que zero")
        @Digits(integer = 3, fraction = 2, message = "peso com no máximo 2 casas decimais") BigDecimal pesoKg,
        @DecimalMin(value = "30.0", message = "temperatura entre 30 e 45 °C")
        @DecimalMax(value = "45.0", message = "temperatura entre 30 e 45 °C")
        @Digits(integer = 2, fraction = 1, message = "temperatura com no máximo 1 casa decimal") BigDecimal temperatura,
        @Size(max = 5000) String avaliacao,
        @Size(max = 5000) String plano,
        @Size(max = 1000) String proximosPassos,
        Long termoId,
        @Valid @Size(max = 20, message = "no máximo 20 itens na receita") List<PrescricaoRequestDTO> prescricoes,
        @Valid @Size(max = 10, message = "no máximo 10 exames") List<ExamePedidoRequestDTO> exames
) {
}
