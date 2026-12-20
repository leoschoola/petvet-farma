package br.com.petvetfarma.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** O CPF não muda depois do cadastro: ele identifica o cliente na loja. */
public record AtualizarClienteRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Pattern(regexp = "\\(?\\d{2}\\)?\\s?\\d{4,5}-?\\d{4}", message = "telefone inválido") String telefone,
        @Email @Size(max = 160) String email,
        @NotNull @Valid EnderecoDTO endereco,
        Boolean consentimentoWhatsapp
) {
    // Boolean (e não boolean): campo ausente no JSON vira null, tratado como "não".
    // Com o tipo primitivo, o Jackson 3 recusaria o corpo inteiro.
}
