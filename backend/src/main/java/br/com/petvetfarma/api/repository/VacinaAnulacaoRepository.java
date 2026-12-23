package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.VacinaAnulacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VacinaAnulacaoRepository extends JpaRepository<VacinaAnulacao, Long> {

    @Query("select a from VacinaAnulacao a where a.vacinaId in (select v.id from VacinaAplicada v where v.pet.id = :petId)")
    List<VacinaAnulacao> doPet(@Param("petId") Long petId);
}
