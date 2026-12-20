package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByCpf(String cpf);

    boolean existsByCpf(String cpf);

    Optional<Cliente> findByUsuarioId(Long usuarioId);

    // Busca do balcão. O Spring Data lê o nome do método e monta o SQL:
    // findTop20 → LIMIT 20; CpfStartingWith → cpf LIKE '123%'; OrderByNomeAsc → ORDER BY nome.
    List<Cliente> findTop20ByCpfStartingWithOrderByNomeAsc(String cpfPrefixo);

    // NomeContainingIgnoreCase → LOWER(nome) LIKE LOWER('%ana%')
    List<Cliente> findTop20ByNomeContainingIgnoreCaseOrderByNomeAsc(String trecho);
}
