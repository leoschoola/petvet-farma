package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.CaixaLancamento;
import br.com.petvetfarma.api.model.TipoLancamentoCaixa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CaixaLancamentoRepository extends JpaRepository<CaixaLancamento, Long> {

    List<CaixaLancamento> findByCaixaIdOrderByCriadoEmAscIdAsc(Long caixaId);

    @Query("""
            select coalesce(sum(l.valor), 0) from CaixaLancamento l
            where l.caixa.id = :caixaId and l.tipo = :tipo
            """)
    BigDecimal somar(@Param("caixaId") Long caixaId, @Param("tipo") TipoLancamentoCaixa tipo);
}
