package br.com.petvetfarma.api.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Consultas de relatório direto em SQL. Aqui não há entidade para mudar, só linhas para ler: com {@code JdbcClient}
 * o banco agrupa e o Hibernate não precisa carregar cada venda.
 */
@Repository
public class RetencaoRepository {

    /** Quem só tinha pets que se foram fica de fora: a loja não manda "como está seu pet?" para quem o perdeu. */
    private static final String SQL = """
            select c.id as cliente_id, max(v.quando) as ultima_visita
            from visita_cliente v join cliente c on c.id = v.cliente_id
            where c.anonimizado_em is null and (not exists (select 1 from pet p where p.cliente_id = c.id)
                   or exists (select 1 from pet p where p.cliente_id = c.id and p.ativo
                              and not exists (select 1 from atendimento a where a.pet_id = p.id and a.tipo = 'EUTANASIA' and a.status = 'ASSINADO')))
            """;

    private final JdbcClient jdbc;

    public RetencaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** O nome dos campos bate com as colunas (cliente_id → clienteId). */
    public record Ausencia(Long clienteId, LocalDateTime ultimaVisita) {
    }

    /** Quem fez a última visita antes de {@code ate}, do mais recente ao mais antigo. */
    public List<Ausencia> semVisitaDesde(LocalDateTime ate, int limite) {
        return jdbc.sql(SQL + " group by c.id having max(v.quando) < :ate order by max(v.quando) desc, c.id limit :limite")
                .param("ate", ate).param("limite", limite).query(Ausencia.class).list();
    }

    public long contarSemVisitaDesde(LocalDateTime ate) {
        return jdbc.sql("select count(*) from (" + SQL + " group by c.id having max(v.quando) < :ate) sumidos")
                .param("ate", ate).query(Long.class).single();
    }

    public Optional<Ausencia> doCliente(Long clienteId) {
        return jdbc.sql(SQL + " and c.id = :id group by c.id").param("id", clienteId).query(Ausencia.class).optional();
    }
}
