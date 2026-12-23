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
     * Põe na fila, ou não faz nada se a chave já existe (devolve 1 ou 0). Conferir antes com um SELECT não
     * bastaria: dois processos poderiam ver "não existe" juntos. E deixar o índice único estourar uma exceção
     * desfaria a transação inteira, inclusive o pedido do cliente.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into mensagem (cliente_id, tipo, chave, texto, status, tentativas, proxima_tentativa_em, expira_em, criado_em)
            values (:clienteId, :tipo, :chave, :texto, 'PENDENTE', 0, :agora, :expiraEm, :agora)
            on conflict (chave) do nothing""")
    int enfileirar(@Param("clienteId") Long clienteId, @Param("tipo") String tipo, @Param("chave") String chave,
                   @Param("texto") String texto, @Param("agora") LocalDateTime agora, @Param("expiraEm") LocalDateTime expiraEm);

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

    @Query("select m.chave from Mensagem m where m.chave in :chaves")
    Set<String> chavesExistentes(@Param("chaves") Collection<String> chaves);

    long countByStatus(StatusMensagem status);
}
