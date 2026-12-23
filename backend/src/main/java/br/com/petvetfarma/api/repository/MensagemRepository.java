package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Mensagem;
import br.com.petvetfarma.api.model.StatusMensagem;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MensagemRepository extends JpaRepository<Mensagem, Long> {

    /**
     * Põe na fila, ou não faz nada se o aviso já está lá (devolve 1 ou 0). A exceção é o aviso que nunca chegou e já
     * foi encerrado (cancelado, ou falhou e venceu): esse volta para a fila com o texto de agora. Conferir antes com um SELECT não
     * bastaria: dois processos poderiam ver "não existe" juntos. E deixar o índice único estourar uma exceção
     * desfaria a transação inteira, inclusive o pedido do cliente.
     * O "for share" lê o consentimento de agora e espera uma exclusão de cadastro em andamento: sem ele, o robô gravaria
     * o nome de quem acabou de sair.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into mensagem (cliente_id, tipo, chave, texto, status, tentativas, proxima_tentativa_em, expira_em, criado_em)
            select c.id, :tipo, :chave, :texto, 'PENDENTE', 0, cast(:agora as timestamp), cast(:expiraEm as timestamp), cast(:agora as timestamp)
            from cliente c where c.id = :clienteId and c.consentimento_whatsapp for share
            on conflict (chave) do update
                set texto = excluded.texto, status = 'PENDENTE', tentativas = 0, motivo = null, criado_em = excluded.criado_em,
                    proxima_tentativa_em = excluded.proxima_tentativa_em, expira_em = excluded.expira_em
                where mensagem.status = 'CANCELADA' or (mensagem.status = 'FALHOU' and mensagem.expira_em < excluded.criado_em)""")
    int enfileirar(@Param("clienteId") Long clienteId, @Param("tipo") String tipo, @Param("chave") String chave,
                   @Param("texto") String texto, @Param("agora") LocalDateTime agora, @Param("expiraEm") LocalDateTime expiraEm);

    /** O pedido andou: um aviso antigo que ainda não saiu chegaria fora de ordem. */
    @Modifying
    @Query(nativeQuery = true, value = """
            update mensagem set status = 'CANCELADA', motivo = 'um aviso mais novo tomou o lugar'
            where chave like :prefixo || '%' and status = 'PENDENTE'""")
    void cancelarPendentes(@Param("prefixo") String prefixo);

    /**
     * Próximas da fila, travadas. SKIP LOCKED: se outro servidor já travou uma linha, esta consulta pula para a
     * seguinte em vez de esperar. É o que deixa dois processos dividirem a fila sem enviar a mesma mensagem.
     */
    @Query(nativeQuery = true, value = """
            select * from mensagem
            where status in ('PENDENTE', 'ENVIANDO') and proxima_tentativa_em <= :agora
              and (:horarioComercial or tipo = 'PEDIDO')
            order by proxima_tentativa_em, id
            limit :limite
            for update skip locked""")
    List<Mensagem> travarProximas(@Param("agora") LocalDateTime agora, @Param("horarioComercial") boolean horarioComercial,
                                  @Param("limite") int limite);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Mensagem m where m.id = :id")
    Optional<Mensagem> travar(@Param("id") Long id);

    @EntityGraph(attributePaths = {"cliente"})
    Optional<Mensagem> findByChave(String chave);

    @EntityGraph(attributePaths = {"cliente"})
    List<Mensagem> findAllByOrderByCriadoEmDescIdDesc(Pageable pagina);

    @EntityGraph(attributePaths = {"cliente"})
    List<Mensagem> findByStatusOrderByCriadoEmDescIdDesc(StatusMensagem status, Pageable pagina);

    /** Quais destes avisos já estão valendo. Mesma regra do "on conflict" acima: o que pode voltar à fila não conta. */
    @Query("""
            select m.chave from Mensagem m where m.chave in :chaves and m.status <> StatusMensagem.CANCELADA
              and not (m.status = StatusMensagem.FALHOU and m.expiraEm < :agora)""")
    Set<String> chavesAtivas(@Param("chaves") Collection<String> chaves, @Param("agora") LocalDateTime agora);

    long countByStatusAndCriadoEmAfter(StatusMensagem status, LocalDateTime desde);
}
