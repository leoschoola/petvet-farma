package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // O Spring Data monta o SQL a partir do nome do método:
    // findByEmail → SELECT ... WHERE email = ?
    Optional<Usuario> findByEmail(String email);

    /** Para mudar senha ou situação da conta: sem a trava, quem gravasse por último desfaria a mudança do outro. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> travar(@Param("id") Long id);

    boolean existsByEmail(String email);

    List<Usuario> findByPerfilNotOrderByNomeAsc(Perfil perfil);
}
