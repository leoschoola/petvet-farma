package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.dto.PainelDTO.Dia;
import br.com.petvetfarma.api.dto.PainelDTO.Origem;
import br.com.petvetfarma.api.model.TipoVenda;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Leituras do painel, sobre as views da migração V7. A view responde "o que conta como faturamento" uma vez só;
 * aqui ficam os agrupamentos. O intervalo é sempre fechado no início e aberto no fim: [de, ate).
 */
@Repository
public class PainelRepository {

    private final JdbcClient jdbc;

    public PainelRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Total(long vendas, BigDecimal faturamento, BigDecimal taxas) {
    }

    public record Produto(Long produtoId, String nome, TipoVenda tipoVenda, long quantidade, BigDecimal total,
                          BigDecimal custo) {
    }

    public Total total(LocalDateTime de, LocalDateTime ate) {
        return jdbc.sql("""
                select count(*) as vendas, coalesce(sum(total), 0) as faturamento, coalesce(sum(taxa), 0) as taxas
                from faturamento where quando >= :de and quando < :ate""")
                .param("de", de).param("ate", ate).query(Total.class).single();
    }

    public List<Dia> porDia(LocalDateTime de, LocalDateTime ate) {
        return jdbc.sql("""
                select cast(quando as date) as dia, sum(total) as total
                from faturamento where quando >= :de and quando < :ate group by 1 order by 1""")
                .param("de", de).param("ate", ate).query(Dia.class).list();
    }

    public List<Origem> porOrigem(LocalDateTime de, LocalDateTime ate) {
        return jdbc.sql("""
                select origem, count(*) as quantidade, sum(total) as total
                from faturamento where quando >= :de and quando < :ate group by origem order by sum(total) desc, origem""")
                .param("de", de).param("ate", ate).query(Origem.class).list();
    }

    /** Custo médio ponderado das entradas que informaram custo. No granel, preço e custo são por kg e a quantidade em gramas. */
    public List<Produto> produtos(LocalDateTime de, LocalDateTime ate) {
        return jdbc.sql("""
                with vendido as (
                    select produto_id, sum(quantidade) as quantidade, round(sum(total), 2) as total
                    from faturamento_item where quando >= :de and quando < :ate group by produto_id
                ), custo as (
                    select produto_id, sum(quantidade * custo_unitario) / sum(quantidade) as medio
                    from movimentacao_estoque
                    where tipo = 'ENTRADA' and custo_unitario is not null and criado_em < :ate group by produto_id
                )
                select p.id as produto_id, p.nome, p.tipo_venda, v.quantidade, v.total,
                       round(c.medio * v.quantidade / case when p.tipo_venda = 'GRANEL' then 1000 else 1 end, 2) as custo
                from vendido v join produto p on p.id = v.produto_id left join custo c on c.produto_id = p.id
                order by v.total desc, p.nome""")
                .param("de", de).param("ate", ate).query(Produto.class).list();
    }

    public long entregasEmAndamento() {
        return contar(jdbc.sql("select count(*) from pedido where status in ('RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA')"));
    }

    public long retiradasDe(LocalDate dia) {
        return contar(jdbc.sql("select count(*) from pedido where status = 'RESERVADO' and data_retirada = :dia").param("dia", dia));
    }

    private static long contar(JdbcClient.StatementSpec consulta) {
        return consulta.query(Long.class).single();
    }
}
