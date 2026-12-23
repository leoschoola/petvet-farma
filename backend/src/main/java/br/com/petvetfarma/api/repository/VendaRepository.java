package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.Venda;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface VendaRepository extends JpaRepository<Venda, Long> {

    /** Carrega itens, produtos, cliente e vendedor de uma vez (evita uma consulta por item). */
    @EntityGraph(attributePaths = {"itens", "itens.produto", "cliente", "vendedor"})
    @Query("select v from Venda v where v.id = :id")
    Optional<Venda> buscarCompleta(@Param("id") Long id);

    @EntityGraph(attributePaths = {"cliente", "vendedor"})
    List<Venda> findByCaixaIdOrderByCriadoEmDescIdDesc(Long caixaId);

    /** Resumo do caixa por forma de pagamento: quantas vendas, quanto entrou, quanto de taxa. */
    @Query("""
            select v.formaPagamento as forma, count(v) as quantidade, sum(v.total) as total, sum(v.taxaValor) as taxas
            from Venda v where v.caixa.id = :caixaId group by v.formaPagamento
            """)
    List<ResumoPorForma> resumirPorForma(@Param("caixaId") Long caixaId);

    /** "Comprar de novo" também olha as compras do cliente no balcão. */
    @Query("""
            select i.produto.id as produtoId, max(v.criadoEm) as ultima, count(i) as vezes
            from VendaItem i join i.venda v
            where v.cliente.id = :clienteId
            group by i.produto.id
            """)
    List<PedidoRepository.Recompra> recompraDoBalcao(@Param("clienteId") Long clienteId);

    interface ResumoPorForma {
        FormaPagamento getForma();
        Long getQuantidade();
        BigDecimal getTotal();
        BigDecimal getTaxas();
    }
}
