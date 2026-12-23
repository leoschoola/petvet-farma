package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Balcão e caixa no PostgreSQL real. O caixa é único na loja inteira (só um aberto), então cada
 * teste começa fechando qualquer caixa que tenha ficado aberto e abrindo um novo.
 */
class CaixaVendaIntegracaoTest extends IntegracaoBase {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private LoteRepository loteRepository;
    @Autowired private MovimentacaoEstoqueRepository movimentacaoRepository;

    private Usuario dono;
    private Usuario funcionario;

    @BeforeEach
    void prepararCaixa() throws Exception {
        dono = criarUsuario(Perfil.DONO);
        funcionario = criarUsuario(Perfil.FUNCIONARIO);
        jdbc.update("""
                update caixa set status = 'FECHADO', fechado_em = now(), fechado_por = aberto_por,
                       valor_esperado = 0, valor_contado = 0, diferenca = 0
                where status = 'ABERTO'""");
        postar(funcionario, "/caixa/abrir", "{\"valorAbertura\":100.00}").andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions postar(Usuario quem, String url, String json)
            throws Exception {
        return mockMvc.perform(post(url).header("Authorization", bearer(quem))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long produto(String preco, String tipoVenda, boolean exigeReceita, boolean controlaValidade)
            throws Exception {
        String json = """
                {"nome":"Produto %s","categoriaId":1,"tipoVenda":"%s","preco":%s,"exigeReceita":%s,
                 "controlaValidade":%s}""".formatted(UUID.randomUUID(), tipoVenda, preco, exigeReceita, controlaValidade);
        String resposta = postar(funcionario, "/produtos", json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(resposta.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }

    private void entrada(long produtoId, long quantidade) throws Exception {
        postar(funcionario, "/estoque/entradas", "{\"produtoId\":%d,\"quantidade\":%d}".formatted(produtoId, quantidade))
                .andExpect(status().isCreated());
    }

    private static String venda(long produtoId, long quantidade, String pagamento) {
        return """
                {"itens":[{"produtoId":%d,"quantidade":%d}],%s}""".formatted(produtoId, quantidade, pagamento);
    }

    @Test
    void diaCompletoDoCaixaComTrocoSangriaEFechamentoComDiferenca() throws Exception {
        long id = produto("30.00", "UNIDADE", false, false);
        entrada(id, 10);

        // Dinheiro: 2 × 30 = 60, recebeu 100, troco 40.
        String resposta = postar(funcionario, "/vendas", venda(id, 2, "\"formaPagamento\":\"DINHEIRO\",\"valorRecebido\":100"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(60.00))
                .andExpect(jsonPath("$.troco").value(40.00))
                .andReturn().getResponse().getContentAsString();

        // Crédito 2x: o funcionário não vê a taxa; o dono vê no comprovante.
        String credito = postar(funcionario, "/vendas", venda(id, 1, "\"formaPagamento\":\"CREDITO\",\"parcelas\":2"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taxaValor").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        long vendaCredito = Long.parseLong(credito.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
        mockMvc.perform(get("/vendas/" + vendaCredito).header("Authorization", bearer(dono)))
                .andExpect(jsonPath("$.taxaPercentual").value(5.39))
                .andExpect(jsonPath("$.taxaValor").value(1.62));

        postar(funcionario, "/caixa/lancamentos", "{\"tipo\":\"SANGRIA\",\"valor\":200,\"motivo\":\"banco\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("sangria maior que o dinheiro no caixa: há R$ 160,00"));
        postar(funcionario, "/caixa/lancamentos", "{\"tipo\":\"SANGRIA\",\"valor\":50,\"motivo\":\"banco\"}")
                .andExpect(status().isCreated())
                // 100 de abertura + 60 em dinheiro − 50 de sangria
                .andExpect(jsonPath("$.dinheiroEsperado").value(110.00))
                .andExpect(jsonPath("$.taxas").value(nullValue()));

        mockMvc.perform(get("/caixa/atual").header("Authorization", bearer(dono)))
                .andExpect(jsonPath("$.quantidadeVendas").value(2))
                .andExpect(jsonPath("$.totalVendas").value(90.00))
                .andExpect(jsonPath("$.taxas").value(1.62))
                .andExpect(jsonPath("$.liquido").value(88.38));

        postar(funcionario, "/caixa/fechar", "{\"valorContado\":105}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem")
                        .value("o dinheiro contado difere do esperado em -R$ 5,00: explique a diferença"));
        postar(funcionario, "/caixa/fechar", "{\"valorContado\":105,\"justificativa\":\"troco errado\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FECHADO"))
                .andExpect(jsonPath("$.diferenca").value(-5.00));

        postar(funcionario, "/vendas", venda(id, 1, "\"formaPagamento\":\"PIX\""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("nenhum caixa aberto: abra o caixa primeiro"));
        mockMvc.perform(get("/caixa/atual").header("Authorization", bearer(funcionario)))
                .andExpect(status().isNoContent());
        assertThat(resposta).contains("\"vendedor\"");
    }

    @Test
    void vendaEntraNoLivroRazaoENaoVendeLoteVencido() throws Exception {
        long id = produto("46.00", "UNIDADE", true, true);
        // Recontagem acha 2 unidades de um lote vencido; depois chega 1 na validade.
        postar(funcionario, "/estoque/entradas", """
                {"produtoId":%d,"tipo":"AJUSTE_POSITIVO","quantidade":2,"lote":"V1","validade":"%s","motivo":"recontagem"}"""
                .formatted(id, LocalDate.now().minusDays(1))).andExpect(status().isCreated());
        postar(funcionario, "/estoque/entradas", """
                {"produtoId":%d,"quantidade":1,"lote":"B2","validade":"%s"}""".formatted(id, LocalDate.now().plusDays(60)))
                .andExpect(status().isCreated());

        String dosDois = """
                {"itens":[{"produtoId":%d,"quantidade":2,"receitaConferida":true}],"formaPagamento":"PIX"}"""
                .formatted(id);
        postar(funcionario, "/vendas", dosDois)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.endsWith(": há 1 un.")));

        postar(funcionario, "/vendas", venda(id, 1, "\"formaPagamento\":\"PIX\""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.endsWith("exige receita: confira a receita antes de vender")));

        postar(funcionario, "/vendas", dosDois.replace("\"quantidade\":2", "\"quantidade\":1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itens[0].receitaConferida").value(true));

        // Saiu do lote B2 (na validade); o vencido continua lá, esperando a baixa como PERDA.
        assertThat(loteRepository.saldoDoProduto(id)).isEqualTo(2);
        assertThat(movimentacaoRepository.somaDoProduto(id)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from movimentacao_estoque where produto_id = ? and tipo = 'VENDA'"
                + " and venda_id is not null", Integer.class, id)).isEqualTo(1);

        postar(funcionario, "/estoque/baixas", """
                {"produtoId":%d,"quantidade":1,"tipo":"VENDA","motivo":"x"}""".formatted(id))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("baixa aceita só AJUSTE_NEGATIVO ou PERDA"));
    }

    @Test
    void descontoAcimaDeDezPorCentoSoComODonoEClienteFicaNaVenda() throws Exception {
        long id = produto("50.00", "UNIDADE", false, false);
        entrada(id, 5);
        Cliente cliente = criarClienteComConta();
        String comDesconto = """
                {"clienteId":%d,"itens":[{"produtoId":%d,"quantidade":1}],"descontoTipo":"VALOR","descontoValor":%s,
                 "formaPagamento":"PIX"}""";

        postar(funcionario, "/vendas", comDesconto.formatted(cliente.getId(), id, "5.01"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("desconto acima de 10% só com o dono"));
        postar(funcionario, "/vendas", comDesconto.formatted(cliente.getId(), id, "5.00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(45.00))
                .andExpect(jsonPath("$.cliente").value(cliente.getNome()));
        postar(dono, "/vendas", comDesconto.formatted(cliente.getId(), id, "20"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(30.00));
    }

    @Test
    void permissoesDoBalcaoDoCaixaEDasTaxas() throws Exception {
        Usuario veterinaria = criarUsuario(Perfil.VETERINARIO);
        Cliente cliente = criarClienteComConta();
        String corpo = venda(1, 1, "\"formaPagamento\":\"PIX\"");

        mockMvc.perform(post("/vendas").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
        postar(veterinaria, "/vendas", corpo).andExpect(status().isForbidden());
        mockMvc.perform(post("/vendas").header("Authorization", bearer(cliente))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)).andExpect(status().isForbidden());
        mockMvc.perform(get("/caixa/atual").header("Authorization", bearer(veterinaria)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/caixa").header("Authorization", bearer(funcionario))).andExpect(status().isForbidden());
        mockMvc.perform(get("/caixa").header("Authorization", bearer(dono))).andExpect(status().isOk());
        mockMvc.perform(get("/taxas-cartao").header("Authorization", bearer(funcionario)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/taxas-cartao").header("Authorization", bearer(dono)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(13));
    }

    @Test
    void validacoesDeVendaCaixaETaxas() throws Exception {
        postar(funcionario, "/vendas", "{\"itens\":[],\"formaPagamento\":\"PIX\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("itens: a venda precisa de pelo menos um item"));
        postar(funcionario, "/caixa/abrir", "{\"valorAbertura\":0}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("já existe um caixa aberto"));

        mockMvc.perform(put("/taxas-cartao").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"forma\":\"CREDITO\",\"parcelas\":3,\"percentual\":120}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("menor que 100%")));
        mockMvc.perform(put("/taxas-cartao").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"forma\":\"PIX\",\"parcelas\":1,\"percentual\":1}]"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("taxa só existe para DEBITO ou CREDITO"));
        mockMvc.perform(put("/taxas-cartao").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"forma\":\"DEBITO\",\"parcelas\":1,\"percentual\":1.99}]"))
                .andExpect(status().isOk());
    }

    @Test
    void oBancoRecusaAlterarVendaELancamento() throws Exception {
        long id = produto("10.00", "UNIDADE", false, false);
        entrada(id, 1);
        postar(funcionario, "/vendas", venda(id, 1, "\"formaPagamento\":\"PIX\"")).andExpect(status().isCreated());
        Long venda = jdbc.queryForObject("select max(id) from venda", Long.class);

        assertThatThrownBy(() -> jdbc.update("update venda set total = 1 where id = ?", venda))
                .hasMessageContaining("imutável");
        assertThatThrownBy(() -> jdbc.update("delete from venda_item where venda_id = ?", venda))
                .hasMessageContaining("imutável");
    }

    /** Cinco caixas do balcão vendem o último item ao mesmo tempo: só uma venda passa. */
    @Test
    void vendasSimultaneasDoUltimoItem() throws Exception {
        long id = produto("15.00", "UNIDADE", false, false);
        entrada(id, 1);
        int pessoas = 5;
        CountDownLatch largada = new CountDownLatch(1);
        List<Callable<Integer>> tarefas = new ArrayList<>();
        for (int i = 0; i < pessoas; i++) {
            tarefas.add(() -> {
                largada.await();
                return postar(funcionario, "/vendas", venda(id, 1, "\"formaPagamento\":\"PIX\""))
                        .andReturn().getResponse().getStatus();
            });
        }
        List<Integer> status = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(pessoas)) {
            List<Future<Integer>> futuros = new ArrayList<>();
            for (Callable<Integer> t : tarefas) {
                futuros.add(pool.submit(t));
            }
            largada.countDown();
            for (Future<Integer> f : futuros) {
                status.add(f.get());
            }
        }
        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(status).filteredOn(s -> s == 422).hasSize(pessoas - 1);
        assertThat(loteRepository.saldoDoProduto(id)).isZero();
    }
}
