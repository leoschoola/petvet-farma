package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.ExameTipo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExameTipoRepository extends JpaRepository<ExameTipo, Long> {
    List<ExameTipo> findByAtivoTrueOrderByNomeAsc();
}
