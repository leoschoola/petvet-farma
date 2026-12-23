package br.com.petvetfarma.api.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * As cópias de dados pessoais espalhadas por outras tabelas, num lugar só. Tabela nova que guarde nome, telefone ou
 * endereço de cliente precisa entrar aqui.
 */
@Repository
public class AnonimizacaoRepository {

    private final JdbcClient jdbc;

    public AnonimizacaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean temPedidoEmAndamento(Long clienteId) {
        return existe("""
                select exists (select 1 from pedido where cliente_id = :id
                    and status in ('RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA', 'RESERVADO'))""", clienteId);
    }

    /** Chamar antes de anonimizar o cliente: precisa do nome dele. */
    public void limparRastros(Long clienteId, Long usuarioId) {
        // Atendimento ainda sem assinatura guarda agora o nome do tutor, que é parte obrigatória do prontuário. A versão
        // sobe para a tela da veterinária recarregar em vez de gravar por cima.
        executar("""
                update atendimento a set tutor_nome = c.nome, versao = a.versao + 1
                from pet p join cliente c on c.id = p.cliente_id
                where p.id = a.pet_id and c.id = :id and a.status = 'RASCUNHO'""", clienteId);
        // O retrato do endereço no pedido. O pedido fica: ele conta no faturamento e no estoque.
        executar("update pedido set endereco_entrega = 'endereço removido' where cliente_id = :id and endereco_entrega is not null", clienteId);
        // As mensagens têm o nome no texto. O que ainda não saiu é cancelado.
        executar("""
                update mensagem set texto = 'texto removido',
                    motivo = case when status in ('PENDENTE', 'ENVIANDO') then 'o cadastro foi removido' else motivo end,
                    status = case when status in ('PENDENTE', 'ENVIANDO') then 'CANCELADA' else status end
                where cliente_id = :id""", clienteId);
        // Pet desativado não recebe lembrete nem atendimento novo; o prontuário continua legível para a veterinária.
        executar("update pet set ativo = false where cliente_id = :id", clienteId);
        if (usuarioId != null) {
            executar("delete from notificacao where usuario_id = :id", usuarioId);
        }
    }

    private boolean existe(String sql, Long id) {
        return jdbc.sql(sql).param("id", id).query(Boolean.class).single();
    }

    private void executar(String sql, Long id) {
        jdbc.sql(sql).param("id", id).update();
    }
}
