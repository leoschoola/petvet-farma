package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.UsuarioResponseDTO;
import br.com.petvetfarma.api.model.Usuario;
import org.springframework.stereotype.Component;

@Component
public class UsuarioMapper {

    /** O hash da senha nunca entra no DTO. */
    public UsuarioResponseDTO paraResponse(Usuario usuario, Long clienteId) {
        return new UsuarioResponseDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPerfil(),
                usuario.getCrmv(), usuario.isAtivo(), clienteId);
    }
}
