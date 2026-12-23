package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.model.Raca;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RacaRepository extends JpaRepository<Raca, Long> {

    List<Raca> findByEspecieOrderByNomeAsc(Especie especie);
}
