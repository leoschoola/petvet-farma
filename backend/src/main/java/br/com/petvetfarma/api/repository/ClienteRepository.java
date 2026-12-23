package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Cliente;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByCpf(String cpf);

    boolean existsByCpf(String cpf);

    Optional<Cliente> findByUsuarioId(Long usuarioId);

    /** Trava o cliente enquanto o crédito dele é usado: dois pedidos simultâneos não gastam o mesmo saldo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.usuario.id = :usuarioId")
    Optional<Cliente> travarPorUsuario(@Param("usuarioId") Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.id = :id")
    Optional<Cliente> travar(@Param("id") Long id);

    // Busca do balcão. O Spring Data lê o nome do método e monta o SQL:
    // findTop20 → LIMIT 20; CpfStartingWith → cpf LIKE '123%'; OrderByNomeAsc → ORDER BY nome.
    List<Cliente> findTop20ByCpfStartingWithOrderByNomeAsc(String cpfPrefixo);

    // NomeContainingIgnoreCase → LOWER(nome) LIKE LOWER('%ana%')
    List<Cliente> findTop20ByAnonimizadoEmIsNullAndNomeContainingIgnoreCaseOrderByNomeAsc(String trecho);
}
