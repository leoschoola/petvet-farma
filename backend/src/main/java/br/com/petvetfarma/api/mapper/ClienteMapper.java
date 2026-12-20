package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.ClienteResponseDTO;
import br.com.petvetfarma.api.dto.ClienteResumoDTO;
import br.com.petvetfarma.api.dto.EnderecoDTO;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.validacao.Documentos;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class ClienteMapper {

    public ClienteResponseDTO paraResponse(Cliente cliente) {
        Cliente.Endereco e = cliente.getEndereco();
        return new ClienteResponseDTO(cliente.getId(), cliente.getNome(), cliente.getCpf(), cliente.getTelefone(),
                cliente.getEmail(),
                new EnderecoDTO(e.cep(), e.logradouro(), e.numero(), e.complemento(), e.bairro(), e.cidade(), e.uf()),
                cliente.isConsentimentoWhatsapp(), cliente.getConsentimentoEm(), cliente.getUsuario() != null);
    }

    public ClienteResumoDTO paraResumo(Cliente cliente) {
        return new ClienteResumoDTO(cliente.getId(), cliente.getNome(), cliente.getCpf(), cliente.getTelefone());
    }

    /** Do DTO para o valor do domínio: CEP só com dígitos, UF em maiúsculas, textos sem espaços nas pontas. */
    public Cliente.Endereco paraEndereco(EnderecoDTO dto) {
        return new Cliente.Endereco(
                Documentos.apenasDigitos(dto.cep()),
                dto.logradouro().trim(),
                dto.numero().trim(),
                dto.complemento() == null || dto.complemento().isBlank() ? null : dto.complemento().trim(),
                dto.bairro().trim(),
                dto.cidade().trim(),
                dto.uf().toUpperCase(Locale.ROOT));
    }
}
