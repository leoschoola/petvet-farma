package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Loja;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * O Spring Data gera a implementação em tempo de execução: findById, save, findAll...
 * já existem sem uma linha de SQL.
 */
public interface LojaRepository extends JpaRepository<Loja, Long> {
}
