package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EnderecoDTO(
        @NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}", message = "cep inválido") String cep,
        @NotBlank @Size(max = 160) String logradouro,
        @NotBlank @Size(max = 20) String numero,
        @Size(max = 80) String complemento,
        @NotBlank @Size(max = 80) String bairro,
        @NotBlank @Size(max = 80) String cidade,
        @NotBlank @Pattern(regexp = "[A-Za-z]{2}", message = "uf inválida") String uf
) {
}
