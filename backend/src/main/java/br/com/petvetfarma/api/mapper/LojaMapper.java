package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.LojaResponseDTO;
import br.com.petvetfarma.api.model.Loja;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Converte a entidade em DTO. A entidade JPA nunca sai pela API: assim um campo novo no banco
 * não vaza sem querer e a resposta não depende de como a tabela está organizada.
 */
@Component
public class LojaMapper {

    public LojaResponseDTO paraResponse(Loja loja) {
        String enderecoCompleto = "%s, %s - %s, %s - %s, %s".formatted(
                loja.getLogradouro(), loja.getNumero(), loja.getBairro(), loja.getCidade(), loja.getUf(), loja.getCep());

        return new LojaResponseDTO(
                loja.getNome(),
                new LojaResponseDTO.EnderecoDTO(
                        loja.getLogradouro(),
                        loja.getNumero(),
                        loja.getBairro(),
                        loja.getCidade(),
                        loja.getUf(),
                        loja.getCep(),
                        loja.getLatitude(),
                        loja.getLongitude()),
                loja.getTelefone(),
                loja.getWhatsapp(),
                loja.getHorarioFuncionamento(),
                new LojaResponseDTO.RedesDTO(
                        "https://www.google.com/maps/search/?api=1&query="
                                + URLEncoder.encode(enderecoCompleto, StandardCharsets.UTF_8),
                        "https://wa.me/" + loja.getWhatsapp(),
                        "https://www.instagram.com/" + loja.getInstagram() + "/"));
    }
}
