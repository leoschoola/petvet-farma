package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.StatusCaixa;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CaixaRepository extends JpaRepository<Caixa, Long> {

    Optional<Caixa> findByStatus(StatusCaixa status);

    /**
     * Caixa aberto, travado (SELECT ... FOR UPDATE). Venda, sangria e fechamento passam por aqui,
     * em fila: ninguém vende num caixa que está sendo fechado.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Caixa c where c.status = br.com.petvetfarma.api.model.StatusCaixa.ABERTO")
    Optional<Caixa> travarAberto();

    List<Caixa> findAllByOrderByAbertoEmDesc(Pageable pagina);
}
