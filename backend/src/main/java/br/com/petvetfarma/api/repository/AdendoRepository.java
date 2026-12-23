package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Adendo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdendoRepository extends JpaRepository<Adendo, Long> {
}
