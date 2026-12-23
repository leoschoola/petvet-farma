package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.ParceiroExame;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ParceiroExameRepository extends JpaRepository<ParceiroExame, Long> {
    List<ParceiroExame> findByAtivoTrueOrderByNomeAsc();
    boolean existsByNomeIgnoreCase(String nome);
}
