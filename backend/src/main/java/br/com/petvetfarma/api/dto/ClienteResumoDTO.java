package br.com.petvetfarma.api.dto;

/** Linha da busca do balcão: só o necessário para escolher o cliente certo. */
public record ClienteResumoDTO(
        Long id,
        String nome,
        String cpf,
        String telefone
) {
}
