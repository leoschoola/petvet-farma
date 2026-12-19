package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

/**
 * O que a API devolve sobre a loja. É um record: imutável, sem getters/setters escritos à mão.
 * Os links (mapa, WhatsApp, Instagram) já vêm prontos para o front não repetir essa regra.
 */
public record LojaResponseDTO(
        String nome,
        EnderecoDTO endereco,
        String telefone,
        String whatsapp,
        String horarioFuncionamento,
        RedesDTO links
) {

    public record EnderecoDTO(
            String logradouro,
            String numero,
            String bairro,
            String cidade,
            String uf,
            String cep,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }

    public record RedesDTO(
            String mapa,
            String whatsapp,
            String instagram
    ) {
    }
}
