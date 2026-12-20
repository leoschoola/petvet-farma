package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // O Spring Data monta o SQL a partir do nome do método:
    // findByEmail → SELECT ... WHERE email = ?
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Usuario> findByPerfilNotOrderByNomeAsc(Perfil perfil);
}
