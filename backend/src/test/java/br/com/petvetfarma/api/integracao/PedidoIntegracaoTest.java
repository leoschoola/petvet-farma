package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.CpfFixture;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.porta.GatewayPagamento;
import br.com.petvetfarma.api.service.PedidoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import java.math.BigDecimal;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Loja online no PostgreSQL real: estoque reservado, crédito, máquina de estados, caixa e travas. */
class PedidoIntegracaoTest extends IntegracaoBase {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PedidoService pedidoService;
    /** Espião no gateway fake: deixa conferir se o estorno aconteceu (e quantas vezes). */
    @MockitoSpyBean private GatewayPagamento gateway;

    private Usuario funcionario;
    private Cliente cliente;

    @BeforeEach
    void preparar() {
        funcionario = criarUsuario(Perfil.FUNCIONARIO);
        cliente = criarClienteComConta(); // CEP 05815-000: dentro da área de entrega
    }

    private ResultActions postar(String token, String url, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions ler(String token, String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", token));
    }

    private long produto(String preco, boolean exigeReceita, long estoque) throws Exception {
        String json = """
                {"nome":"Produto %s","categoriaId":1,"tipoVenda":"UNIDADE","preco":%s,"exigeReceita":%s,
                 "controlaValidade":false}""".formatted(UUID.randomUUID(), preco, exigeReceita);
        String resposta = postar(bearer(funcionario), "/produtos", json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(resposta.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
        if (estoque > 0) {
            postar(bearer(funcionario), "/estoque/entradas", "{\"produtoId\":%d,\"quantidade\":%d}".formatted(id, estoque))
                    .andExpect(status().isCreated());
        }
        return id;
    }

    /** O caixa é um só na loja: fecha o que estiver aberto (por SQL) para o teste começar do zero. */
    private void fecharCaixaAberto() {
        jdbc.update("""
                update caixa set status = 'FECHADO', fechado_em = now(), fechado_por = aberto_por,
                       valor_esperado = 0, valor_contado = 0, diferenca = 0
                where status = 'ABERTO'""");
    }

    private static long id(String json) {
        return Long.parseLong(json.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }

    /** Um dia válido para retirar: hoje, ou amanhã se hoje for domingo (a loja não abre). */
    private static LocalDate diaDeRetirada() {
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        return hoje.getDayOfWeek() == DayOfWeek.SUNDAY ? hoje.plusDays(1) : hoje;
    }

    private static String entrega(long produtoId, long qtd, String extra) {
        return """
                {"tipo":"ENTREGA","itens":[{"produtoId":%d,"quantidade":%d}],"pagamento":{"metodo":"PIX"}%s}"""
                .formatted(produtoId, qtd, extra);
    }

    private static String retirada(long produtoId, long qtd, LocalDate dia) {
        return """
                {"tipo":"RETIRADA","itens":[{"produtoId":%d,"quantidade":%d}],"dataRetirada":"%s",
                 "pagamento":{"metodo":"CARTAO"}}""".formatted(produtoId, qtd, dia);
    }

    private long saldo(long produtoId) throws Exception {
        String json = ler(bearer(funcionario), "/estoque/produtos/" + produtoId).andReturn().getResponse().getContentAsString();
        return Long.parseLong(json.replaceAll("(?s).*\"saldo\":(\\d+).*", "$1"));
    }

    @Test
    void entregaDentroDos3KmPagaTudoEAvancaAteEntregueComAvisos() throws Exception {
        jdbc.update("update cliente set consentimento_whatsapp = true where id = ?", cliente.getId());
        long p = produto("20.00", false, 10);
        String json = postar(bearer(cliente), "/pedidos", entrega(p, 2, ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RECEBIDO"))
                .andExpect(jsonPath("$.frete").value(5.00))
                .andExpect(jsonPath("$.total").value(45.00))
                .andExpect(jsonPath("$.pagoOnline").value(45.00))
                .andExpect(jsonPath("$.enderecoEntrega", containsString("CEP 05815-000")))
                .andReturn().getResponse().getContentAsString();
        long pedido = id(json);
        assertThat(saldo(p)).isEqualTo(8);

        for (String esperado : List.of("SEPARANDO", "SAIU_PARA_ENTREGA", "ENTREGUE")) {
            postar(bearer(funcionario), "/pedidos/" + pedido + "/avancar", "")
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(esperado));
        }
        postar(bearer(funcionario), "/pedidos/" + pedido + "/avancar", "")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("o pedido já está entregue"));
        postar(bearer(cliente), "/pedidos/" + pedido + "/cancelar", "")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("o pedido está entregue e não pode ir para cancelado"));

        ler(bearer(cliente), "/pedidos/" + pedido).andExpect(jsonPath("$.eventos", hasSize(4)));
        ler(bearer(cliente), "/notificacoes").andExpect(jsonPath("$.naoLidas").value(4));
        assertThat(jdbc.queryForList("select chave from mensagem where cliente_id = ? order by id", String.class, cliente.getId()))
                .as("cada aviso também entra na fila do WhatsApp")
                .containsExactly("pedido:" + pedido + ":RECEBIDO", "pedido:" + pedido + ":SEPARANDO",
                        "pedido:" + pedido + ":SAIU_PARA_ENTREGA", "pedido:" + pedido + ":ENTREGUE");
        mockMvc.perform(post("/notificacoes/lidas").header("Authorization", bearer(cliente))).andExpect(status().isNoContent());
        ler(bearer(cliente), "/notificacoes").andExpect(jsonPath("$.naoLidas").value(0));
        ler(bearer(cliente), "/pedidos/comprar-de-novo").andExpect(jsonPath("$[0].produto.id").value(p))
                .andExpect(jsonPath("$[0].vezes").value(1));
    }

    @Test
    void foraDaAreaSoRetiraECepEhConsultadoSemLogin() throws Exception {
        Usuario usuario = criarUsuario(Perfil.CLIENTE);
        Cliente longe = new Cliente("Cliente Longe", CpfFixture.novo(), "11900000000", usuario.getEmail(),
                new Cliente.Endereco("01001000", "Praça da Sé", "1", null, "Sé", "São Paulo", "SP"));
        longe.vincularUsuario(usuario);
        longe = clienteRepository.save(longe);
        long p = produto("10.00", false, 5);

        postar(bearer(longe), "/pedidos", entrega(p, 1, ""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value(
                        "entregamos só até 3 km da loja: o CEP 01001-000 fica fora da área. Escolha retirar na loja"));
        postar(bearer(longe), "/pedidos", retirada(p, 1, diaDeRetirada())).andExpect(status().isCreated());

        mockMvc.perform(get("/entrega/cep/05815-000")).andExpect(status().isOk())
                .andExpect(jsonPath("$.atende").value(true)).andExpect(jsonPath("$.frete").value(5.00));
        mockMvc.perform(get("/entrega/cep/01001000")).andExpect(jsonPath("$.atende").value(false));
    }

    @Test
    void reservaCanceladaViraCreditoQueAbateOProximoPedido() throws Exception {
        long p = produto("50.00", false, 10);
        String json = postar(bearer(cliente), "/pedidos", retirada(p, 2, diaDeRetirada()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVADO"))
                .andExpect(jsonPath("$.sinal").value(20.00))
                .andExpect(jsonPath("$.restante").value(80.00))
                .andExpect(jsonPath("$.frete").value(0.00))
                .andReturn().getResponse().getContentAsString();
        assertThat(saldo(p)).isEqualTo(8); // reservado sai do estoque vendável na hora

        postar(bearer(cliente), "/pedidos/" + id(json) + "/cancelar", "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
        assertThat(saldo(p)).isEqualTo(10);
        ler(bearer(cliente), "/pedidos/credito").andExpect(jsonPath("$.saldo").value(20.00));

        // Entrega de 1 × 50 + 5 de frete = 55: o crédito cobre 20, o Pix cobra 35.
        String entrega = postar(bearer(cliente), "/pedidos", entrega(p, 1, ",\"usarCredito\":true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creditoUsado").value(20.00))
                .andExpect(jsonPath("$.pagoOnline").value(35.00))
                .andReturn().getResponse().getContentAsString();
        ler(bearer(cliente), "/pedidos/credito").andExpect(jsonPath("$.saldo").value(0.00))
                .andExpect(jsonPath("$.extrato", hasSize(2)));

        // Entrega cancelada antes da separação: o crédito usado volta.
        postar(bearer(funcionario), "/pedidos/" + id(entrega) + "/cancelar", "").andExpect(status().isOk());
        ler(bearer(cliente), "/pedidos/credito").andExpect(jsonPath("$.saldo").value(20.00));
    }

    @Test
    void pagamentoRecusadoNaoDeixaPedidoNemEstoqueReservado() throws Exception {
        long p = produto("30.00", false, 3);
        postar(bearer(cliente), "/pedidos", """
                {"tipo":"ENTREGA","itens":[{"produtoId":%d,"quantidade":3}],
                 "pagamento":{"metodo":"CARTAO","simularRecusa":true}}""".formatted(p))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("pagamento recusado pela operadora (simulação)"));
        assertThat(saldo(p)).isEqualTo(3);
        ler(bearer(cliente), "/pedidos/meus").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void retiradaPagaORestanteNoCaixaEEntraNoDinheiroEsperado() throws Exception {
        fecharCaixaAberto();
        long p = produto("25.00", false, 5);
        long pedido = id(postar(bearer(cliente), "/pedidos", retirada(p, 2, diaDeRetirada()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        postar(bearer(funcionario), "/pedidos/" + pedido + "/retirada", "{\"formaPagamento\":\"DINHEIRO\",\"valorRecebido\":50}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("nenhum caixa aberto: abra o caixa primeiro"));
        postar(bearer(funcionario), "/caixa/abrir", "{\"valorAbertura\":100}").andExpect(status().isCreated());

        // Total 50, sinal 10 já pago: faltam 40. Recebeu 50, troco 10.
        postar(bearer(funcionario), "/pedidos/" + pedido + "/retirada", "{\"formaPagamento\":\"DINHEIRO\",\"valorRecebido\":50}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRADO"))
                .andExpect(jsonPath("$.retiradaValor").value(40.00))
                .andExpect(jsonPath("$.retiradaTroco").value(10.00));
        ler(bearer(funcionario), "/caixa/atual").andExpect(jsonPath("$.dinheiroEsperado").value(140.00));
        postar(bearer(funcionario), "/pedidos/" + pedido + "/retirada", "{\"formaPagamento\":\"PIX\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("o pedido está retirado na loja e não pode ir para retirado na loja"));
    }

    @Test
    void reservaVencidaExpiraDevolveEstoqueEViraCredito() throws Exception {
        long p = produto("15.00", false, 4);
        long pedido = id(postar(bearer(cliente), "/pedidos", retirada(p, 4, diaDeRetirada()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertThat(saldo(p)).isZero();
        jdbc.update("update pedido set data_retirada = current_date - 1 where id = ?", pedido);
        fecharCaixaAberto();
        postar(bearer(funcionario), "/caixa/abrir", "{\"valorAbertura\":0}").andExpect(status().isCreated());

        postar(bearer(funcionario), "/pedidos/" + pedido + "/retirada", "{\"formaPagamento\":\"PIX\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem", containsString("a reserva venceu em")));
        assertThat(pedidoService.reservasVencidas()).contains(pedido);
        assertThat(pedidoService.expirar(pedido)).isTrue();
        assertThat(pedidoService.expirar(pedido)).isFalse(); // rodar de novo não duplica nada

        ler(bearer(cliente), "/pedidos/" + pedido).andExpect(jsonPath("$.status").value("EXPIRADO"));
        assertThat(saldo(p)).isEqualTo(4);
        ler(bearer(cliente), "/pedidos/credito").andExpect(jsonPath("$.saldo").value(12.00));
    }

    @Test
    void posseEPermissoesERegrasDoCarrinho() throws Exception {
        long p = produto("10.00", false, 5);
        long receita = produto("40.00", true, 5);
        long pedido = id(postar(bearer(cliente), "/pedidos", entrega(p, 1, ""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        Cliente outro = criarClienteComConta();
        ler(bearer(outro), "/pedidos/" + pedido).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("este pedido não é seu"));
        postar(bearer(outro), "/pedidos/" + pedido + "/cancelar", "").andExpect(status().isForbidden());
        ler(bearer(criarUsuario(Perfil.VETERINARIO)), "/pedidos/" + pedido).andExpect(status().isForbidden());
        ler(bearer(funcionario), "/pedidos/" + pedido).andExpect(status().isOk())
                .andExpect(jsonPath("$.proximoStatus").value("SEPARANDO"));
        mockMvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(entrega(p, 1, "")))
                .andExpect(status().isUnauthorized());
        postar(bearer(funcionario), "/pedidos", entrega(p, 1, "")).andExpect(status().isForbidden());
        postar(bearer(cliente), "/pedidos/" + pedido + "/avancar", "").andExpect(status().isForbidden());

        postar(bearer(cliente), "/pedidos", entrega(receita, 1, ""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem", containsString("exige receita: compre no balcão")));
        postar(bearer(cliente), "/pedidos", retirada(p, 1, diaDeRetirada().plusDays(10)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem", containsString("a retirada vai de hoje até")));
        postar(bearer(cliente), "/pedidos", "{\"tipo\":\"ENTREGA\",\"itens\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("itens: o carrinho está vazio"));
        postar(bearer(cliente), "/pedidos", "{\"tipo\":\"ENTREGA\",\"itens\":[{\"produtoId\":%d,\"quantidade\":1}]}".formatted(p))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("escolha como pagar: Pix ou cartão"));
    }

    @Test
    void doisClientesReservandoAUltimaUnidadeSoUmLeva() throws Exception {
        long p = produto("60.00", false, 1);
        List<Cliente> clientes = List.of(criarClienteComConta(), criarClienteComConta(), criarClienteComConta());
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(clientes.size());
        List<Future<Integer>> respostas = new ArrayList<>();
        for (Cliente c : clientes) {
            Callable<Integer> tarefa = () -> {
                largada.await();
                return postar(bearer(c), "/pedidos", retirada(p, 1, diaDeRetirada())).andReturn().getResponse().getStatus();
            };
            respostas.add(pool.submit(tarefa));
        }
        largada.countDown();
        List<Integer> status = new ArrayList<>();
        for (Future<Integer> f : respostas) {
            status.add(f.get());
        }
        pool.shutdown();
        assertThat(status).containsExactlyInAnyOrder(201, 422, 422);
        assertThat(saldo(p)).isZero();
    }

    @Test
    void itemEEventoDoPedidoSaoImutaveisNoBanco() throws Exception {
        long p = produto("10.00", false, 2);
        long pedido = id(postar(bearer(cliente), "/pedidos", entrega(p, 1, ""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertThatThrownBy(() -> jdbc.update("update pedido_item set preco_unitario = 1 where pedido_id = ?", pedido))
                .hasMessageContaining("pedido_item é imutável");
        assertThatThrownBy(() -> jdbc.update("delete from pedido_evento where pedido_id = ?", pedido))
                .hasMessageContaining("pedido_evento é imutável");
    }

    @Test
    void entregaCanceladaEstornaUmaVezSoDepoisDeGravar() throws Exception {
        long p = produto("50.00", false, 5);
        String json = postar(bearer(cliente), "/pedidos", entrega(p, 1, "")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        postar(bearer(cliente), "/pedidos/" + id(json) + "/cancelar", "").andExpect(status().isOk());
        postar(bearer(cliente), "/pedidos/" + id(json) + "/cancelar", "").andExpect(status().isUnprocessableContent());
        verify(gateway, times(1)).estornar(anyString(), eq(new BigDecimal("55.00")));
    }

    @Test
    void reservaSoSeguraLoteQueAindaEstaNaValidadeNoDiaDaRetirada() throws Exception {
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        LocalDate dia = hoje.plusDays(3).getDayOfWeek() == DayOfWeek.SUNDAY ? hoje.plusDays(4) : hoje.plusDays(3);
        String resposta = postar(bearer(funcionario), "/produtos", """
                {"nome":"Vermífugo %s","categoriaId":6,"tipoVenda":"UNIDADE","preco":20.00,"exigeReceita":false,
                 "controlaValidade":true}""".formatted(UUID.randomUUID()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long p = id(resposta);
        String entrada = "{\"produtoId\":%d,\"quantidade\":5,\"lote\":\"%s\",\"validade\":\"%s\"}";
        postar(bearer(funcionario), "/estoque/entradas", entrada.formatted(p, "VENCE-LOGO", hoje.plusDays(1)))
                .andExpect(status().isCreated());
        postar(bearer(funcionario), "/estoque/entradas", entrada.formatted(p, "VENCE-DEPOIS", hoje.plusDays(90)))
                .andExpect(status().isCreated());

        // Para o dia da retirada só valem 5 unidades: o lote que vence amanhã não serve.
        postar(bearer(cliente), "/pedidos", retirada(p, 6, dia))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value(containsString("estoque insuficiente")));
        String json = postar(bearer(cliente), "/pedidos", retirada(p, 2, dia)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<String> lotes = jdbc.queryForList("""
                select l.codigo from movimentacao_estoque m join lote l on l.id = m.lote_id where m.pedido_id = ?""",
                String.class, id(json));
        assertThat(lotes).containsExactly("VENCE-DEPOIS");
    }

    @Test
    void reservaComSinalQueArredondaParaZeroEhRecusada() throws Exception {
        long p = produto("0.02", false, 5);
        postar(bearer(cliente), "/pedidos", retirada(p, 1, diaDeRetirada()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("valor pequeno demais para reservar: aumente a quantidade"));
    }
}
