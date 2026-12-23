package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.model.TipoVenda;
import br.com.petvetfarma.api.validacao.CodigoBarras;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Cadastro e edição de produto. {@code preco}: por unidade, ou por kg se for GRANEL.
 * {@code estoqueMinimo}: na unidade base (unidades, ou gramas no granel).
 * O tipo de venda só vale no cadastro; na edição é ignorado.
 */
public record ProdutoRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @Size(max = 500) String descricao,
        @NotNull Long categoriaId,
        @CodigoBarras String codigoBarras,
        Especie especie,
        @NotNull TipoVenda tipoVenda,
        @NotNull @DecimalMin(value = "0.01", message = "o preço precisa ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "o preço aceita no máximo 2 casas decimais") BigDecimal preco,
        Boolean exigeReceita,
        Boolean controlaValidade,
        Boolean controlado,
        @PositiveOrZero Long estoqueMinimo,
        Boolean ativo
) {
}
