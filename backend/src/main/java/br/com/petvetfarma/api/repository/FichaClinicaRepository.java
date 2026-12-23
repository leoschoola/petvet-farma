package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.FichaClinica;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FichaClinicaRepository extends JpaRepository<FichaClinica, Long> {
}
