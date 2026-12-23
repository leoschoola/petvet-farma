package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Lote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface LoteRepository extends JpaRepository<Lote, Long> {

    Optional<Lote> findByProdutoIdAndCodigo(Long produtoId, String codigo);

    /** FEFO: lotes com saldo, do que vence antes ao que vence depois; sem validade por último. */
    @Query("""
            select l from Lote l
            where l.produto.id = :produtoId and l.quantidadeAtual > 0
            order by l.validade asc nulls last, l.id asc
            """)
    List<Lote> lotesComSaldoEmOrdemFefo(@Param("produtoId") Long produtoId);

    /** FEFO para venda: só lotes com saldo e dentro da validade. Vencido não se vende. */
    @Query("""
            select l from Lote l
            where l.produto.id = :produtoId and l.quantidadeAtual > 0
              and (l.validade is null or l.validade >= :hoje)
            order by l.validade asc nulls last, l.id asc
            """)
    List<Lote> lotesVendaveisEmOrdemFefo(@Param("produtoId") Long produtoId, @Param("hoje") LocalDate hoje);

    List<Lote> findByProdutoIdOrderByValidadeAscIdAsc(Long produtoId);

    /** Saldo de vários produtos numa consulta só (evita N+1 na listagem do estoque). */
    @Query("""
            select l.produto.id as produtoId, sum(l.quantidadeAtual) as saldo,
                   min(case when l.quantidadeAtual > 0 then l.validade end) as proximaValidade
            from Lote l where l.produto.id in :ids group by l.produto.id
            """)
    List<ResumoEstoque> resumir(@Param("ids") Collection<Long> ids);

    /** Produtos que têm saldo em algum lote ainda na validade (vencido não conta como disponível). */
    @Query("""
            select distinct l.produto.id from Lote l
            where l.produto.id in :ids and l.quantidadeAtual > 0 and (l.validade is null or l.validade >= :hoje)
            """)
    Set<Long> idsDisponiveis(@Param("ids") Collection<Long> ids, @Param("hoje") LocalDate hoje);

    /** Lotes com saldo que vencem até a data (vencidos incluídos). */
    @Query("""
            select l from Lote l join fetch l.produto p
            where l.quantidadeAtual > 0 and l.validade is not null and l.validade <= :ate and p.ativo = true
            order by l.validade asc
            """)
    List<Lote> vencendoAte(@Param("ate") LocalDate ate);

    @Query("select coalesce(sum(l.quantidadeAtual), 0) from Lote l where l.produto.id = :produtoId")
    long saldoDoProduto(@Param("produtoId") Long produtoId);

    /** Projeção: o Spring Data cria a implementação a partir dos aliases da consulta. */
    interface ResumoEstoque {
        Long getProdutoId();
        Long getSaldo();
        LocalDate getProximaValidade();
    }
}
