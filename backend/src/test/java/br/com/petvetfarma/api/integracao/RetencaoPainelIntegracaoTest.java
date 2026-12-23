package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.CpfFixture;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Mensagem;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.StatusMensagem;
import br.com.petvetfarma.api.model.TipoMensagem;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.porta.MensageiroWhatsApp;
import br.com.petvetfarma.api.repository.MensagemRepository;
import br.com.petvetfarma.api.service.EnvioMensagensService;
import br.com.petvetfarma.api.service.MensagemService;
import br.com.petvetfarma.api.service.RetencaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fila de WhatsApp, rotinas de retenção, painel e área de entrega no PostgreSQL real. */
class RetencaoPainelIntegracaoTest extends IntegracaoBase {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transacao;
    @Autowired private MensagemService mensagemService;
    @Autowired private MensagemRepository mensagemRepository;
    @Autowired private EnvioMensagensService envioService;
    @Autowired private RetencaoService retencaoService;
    @MockitoSpyBean private MensageiroWhatsApp whatsApp;

    private final LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    private Usuario dono;
    private Cliente cliente;

    @BeforeEach
    void preparar() {
        jdbc.update("delete from mensagem"); // fila compartilhada: o envio pegaria a mensagem de outro teste
        dono = criarUsuario(Perfil.DONO);
        cliente = clienteQueAceita(true);
    }

    private Cliente clienteQueAceita(boolean aceita) {
        Usuario usuario = criarUsuario(Perfil.CLIENTE);
        Cliente c = new Cliente("Marina Costa", CpfFixture.novo(), "11900001234", usuario.getEmail(),
                new Cliente.Endereco("05815000", "Rua A", "1", null, "Bairro", "São Paulo", "SP"));
        c.vincularUsuario(usuario);
        c.definirConsentimentoWhatsapp(aceita);
        return clienteRepository.save(c);
    }

    private ResultActions chamar(HttpMethod metodo, Usuario quem, String url, String json) throws Exception {
        var requisicao = request(metodo, url).header("Authorization", bearer(quem));
        return mockMvc.perform(json == null ? requisicao : requisicao.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions ler(Usuario quem, String url) throws Exception {
        return chamar(HttpMethod.GET, quem, url, null);
    }

    private boolean enfileirar(Cliente c, String chave) {
        return Boolean.TRUE.equals(transacao.execute(t -> mensagemService.enfileirar(c, TipoMensagem.PEDIDO, chave, "oi")));
    }

    private Mensagem mensagem(String chave) {
        return mensagemRepository.findByChave(chave).orElseThrow();
    }

    private long produto(String tipoVenda, String preco) {
        return jdbc.queryForObject("""
                insert into produto (nome, categoria_id, tipo_venda, preco, criado_em)
                values (?, 1, ?, ?, now()) returning id""", Long.class, "Produto " + UUID.randomUUID(), tipoVenda, new BigDecimal(preco));
    }

    private void compra(long produto, long quantidade, String custo) {
        long lote = jdbc.queryForObject("insert into lote (produto_id, codigo, quantidade_atual, criado_em) values (?, 'L1', ?, now()) "
                + "on conflict (produto_id, codigo) do update set quantidade_atual = lote.quantidade_atual + excluded.quantidade_atual returning id",
                Long.class, produto, quantidade);
        jdbc.update("""
                insert into movimentacao_estoque (produto_id, lote_id, tipo, quantidade, custo_unitario, usuario_id, criado_em)
                values (?, ?, 'ENTRADA', ?, ?, ?, timestamp '2001-01-01 08:00')""", produto, lote, quantidade, new BigDecimal(custo), dono.getId());
    }

    /** Venda pronta no banco, na data pedida (pela API a data é sempre agora). */
    private void venda(Cliente quem, LocalDateTime quando, long produto, long quantidade, String subtotal, String desconto, String taxa) {
        long caixa = jdbc.queryForObject("""
                insert into caixa (status, aberto_por, aberto_em, valor_abertura, fechado_por, fechado_em, valor_esperado, valor_contado, diferenca)
                values ('FECHADO', ?, ?, 0, ?, ?, 0, 0, 0) returning id""", Long.class, dono.getId(), quando, dono.getId(), quando);
        BigDecimal bruto = new BigDecimal(subtotal);
        long venda = jdbc.queryForObject("""
                insert into venda (caixa_id, cliente_id, vendedor_id, criado_em, subtotal, desconto, total, forma_pagamento, parcelas,
                                   taxa_percentual, taxa_valor)
                values (?, ?, ?, ?, ?, ?, ?, 'DEBITO', 1, 1.99, ?) returning id""", Long.class, caixa, quem == null ? null : quem.getId(),
                dono.getId(), quando, bruto, new BigDecimal(desconto), bruto.subtract(new BigDecimal(desconto)), new BigDecimal(taxa));
        jdbc.update("""
                insert into venda_item (venda_id, produto_id, quantidade, preco_unitario, total, receita_conferida)
                values (?, ?, ?, 10, ?, false)""", venda, produto, quantidade, bruto);
    }

    private void visitou(Cliente quem, int diasAtras) {
        venda(quem, hoje.minusDays(diasAtras).atTime(18, 30), produto("UNIDADE", "10"), 1, "10.00", "0", "0");
    }

    private long pet(Cliente tutor, String nome) {
        return jdbc.queryForObject("""
                insert into pet (cliente_id, nome, especie, raca_id, sexo, data_nascimento, castrado, ativo, criado_em)
                select ?, ?, 'CAO', min(id), 'MACHO', date '2020-01-01', true, true, now() from raca where especie = 'CAO' returning id""",
                Long.class, tutor.getId(), nome);
    }

    private long vacina(long pet, LocalDate proxima) {
        return jdbc.queryForObject("""
                insert into vacina_aplicada (pet_id, tipo, grupo, aplicada_em, proxima_dose, na_loja, registrado_por, registrado_em)
                values (?, 'V10', 'POLIVALENTE_CANINA', ?, ?, true, ?, now()) returning id""", Long.class, pet, hoje.minusDays(360), proxima, dono.getId());
    }

    private void eutanasia(long pet, boolean assinada) {
        long termo = jdbc.queryForObject("""
                insert into termo_consentimento (pet_id, tipo, procedimento, riscos, status, responsavel_nome, registrado_por, registrado_em)
                values (?, 'EUTANASIA', 'x', 'x', 'ASSINADO', 'x', ?, now()) returning id""", Long.class, pet, dono.getId());
        jdbc.update("""
                insert into atendimento (pet_id, veterinario_id, tipo, status, termo_id, iniciado_em, atualizado_em)
                values (?, ?, 'EUTANASIA', 'RASCUNHO', ?, ?, now())""", pet, dono.getId(), termo, hoje.minusDays(35).atTime(10, 0));
        if (assinada) {
            jdbc.update("""
                    update atendimento set status = 'ASSINADO', assinado_em = now(), crmv_assinatura = 'x', queixa = 'x', avaliacao = 'x',
                           plano = 'x', proximos_passos = 'x', paciente_nome = 'x', paciente_descricao = 'x', tutor_nome = 'x'
                    where pet_id = ?""", pet);
        }
    }

    // ------------------------------------------------------------------ outbox

    @Test
    void mesmaChaveEntraUmaVezESemConsentimentoNaoEntra() {
        assertThat(enfileirar(cliente, "t:1")).isTrue();
        assertThat(enfileirar(cliente, "t:1")).isFalse();
        assertThat(enfileirar(clienteQueAceita(false), "t:2")).isFalse();
        assertThat(mensagemRepository.count()).isEqualTo(1);
    }

    @Test
    void avisoSoExisteSeATransacaoDaRegraTerminar() {
        assertThatThrownBy(() -> mensagemService.enfileirar(cliente, TipoMensagem.PEDIDO, "t:sem", "oi"))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> transacao.executeWithoutResult(t -> {
            mensagemService.enfileirar(cliente, TipoMensagem.PEDIDO, "t:desfeita", "oi");
            throw new IllegalStateException("o pedido falhou depois");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(mensagemRepository.findByChave("t:desfeita")).isEmpty();
    }

    @Test
    void enviaUmaVezEComOCodigoDoPais() {
        enfileirar(cliente, "t:ok");

        assertThat(envioService.enviarPendentes()).isEqualTo(1);
        assertThat(envioService.enviarPendentes()).isZero();

        verify(whatsApp, times(1)).enviar("5511900001234", "oi", "t:ok");
        assertThat(mensagem("t:ok").getStatus()).isEqualTo(StatusMensagem.ENVIADA);
    }

    @Test
    void quedaDoWhatsAppDeixaNaFilaEDepoisEnvia() {
        enfileirar(cliente, "t:queda");
        doThrow(new IllegalStateException("fora do ar")).doCallRealMethod().when(whatsApp).enviar(any(), any(), eq("t:queda"));

        envioService.enviarPendentes();
        assertThat(mensagem("t:queda").getStatus()).isEqualTo(StatusMensagem.PENDENTE);
        assertThat(envioService.enviarPendentes()).as("espera antes de tentar de novo").isZero();

        jdbc.update("update mensagem set proxima_tentativa_em = criado_em");
        envioService.enviarPendentes();
        assertThat(mensagem("t:queda").getStatus()).isEqualTo(StatusMensagem.ENVIADA);
        assertThat(mensagem("t:queda").getTentativas()).isEqualTo(2);
    }

    @Test
    void consentimentoEConferidoDeNovoNaHoraDeEnviar() {
        enfileirar(cliente, "t:saiu");
        jdbc.update("update cliente set consentimento_whatsapp = false where id = ?", cliente.getId());

        envioService.enviarPendentes();

        verify(whatsApp, never()).enviar(any(), any(), eq("t:saiu"));
        assertThat(mensagem("t:saiu").getStatus()).isEqualTo(StatusMensagem.CANCELADA);
    }

    @Test
    void doisServidoresDividemAFilaSemRepetir() throws Exception {
        for (int i = 0; i < 4; i++) {
            enfileirar(cliente, "t:fila" + i);
        }
        LocalDateTime agora = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).plusMinutes(1);

        transacao.executeWithoutResult(t -> {
            List<Long> meus = mensagemRepository.travarProximas(agora, true, 2).stream().map(Mensagem::getId).toList();
            // Outra conexão, com a primeira transação ainda aberta: SKIP LOCKED devolve as outras, sem esperar.
            List<Long> doOutro = CompletableFuture.supplyAsync(() -> transacao.execute(t2 ->
                    mensagemRepository.travarProximas(agora, true, 10).stream().map(Mensagem::getId).toList()))
                    .orTimeout(10, TimeUnit.SECONDS).join();
            assertThat(meus).hasSize(2);
            assertThat(doOutro).hasSize(2).doesNotContainAnyElementsOf(meus);
        });
    }

    @Test
    void respostaAtrasadaNaoMexeNoQueOutraRodadaJaPegou() {
        enfileirar(cliente, "t:lenta");
        MensagemService.Envio primeira = mensagemService.reservarProxima().orElseThrow();
        jdbc.update("update mensagem set proxima_tentativa_em = criado_em"); // o processo sumiu: a reserva venceu
        MensagemService.Envio segunda = mensagemService.reservarProxima().orElseThrow();

        mensagemService.tentarDepois(primeira);
        assertThat(mensagem("t:lenta").getStatus()).isEqualTo(StatusMensagem.ENVIANDO);
        mensagemService.confirmar(segunda);
        assertThat(mensagem("t:lenta").getStatus()).isEqualTo(StatusMensagem.ENVIADA);
    }

    @Test
    void lembreteEsperaOHorarioComercialMasOPedidoNao() {
        transacao.executeWithoutResult(t -> mensagemService.enfileirar(cliente, TipoMensagem.VACINA, "t:vac", "oi"));
        enfileirar(cliente, "t:ped");
        LocalDateTime agora = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).plusMinutes(1);

        List<String> foraDeHora = transacao.execute(t -> mensagemRepository.travarProximas(agora, false, 10).stream().map(Mensagem::getChave).toList());
        assertThat(foraDeHora).containsExactly("t:ped");
    }

    @Test
    void donoReenviaOQueFalhou() throws Exception {
        enfileirar(cliente, "t:num");
        jdbc.update("update cliente set telefone = '11900000000' where id = ?", cliente.getId());
        envioService.enviarPendentes();
        long id = mensagem("t:num").getId();
        ler(dono, "/retencao/mensagens?status=FALHOU").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].motivo").value("o número não recebe WhatsApp"));

        chamar(HttpMethod.POST, dono, "/retencao/mensagens/" + id + "/reenviar", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE"));
        chamar(HttpMethod.POST, dono, "/retencao/mensagens/" + id + "/reenviar", null).andExpect(status().isUnprocessableContent());
        chamar(HttpMethod.POST, dono, "/retencao/mensagens/999999/reenviar", null).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ retenção

    @Test
    void sumidosPorCorteSemContarVendaSemCliente() throws Exception {
        visitou(cliente, 30);
        Cliente recente = clienteQueAceita(true);
        visitou(recente, 29);
        visitou(null, 80);

        ler(dono, "/retencao/sumidos?dias=30").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].clienteId", hasItem(cliente.getId().intValue())))
                .andExpect(jsonPath("$[*].clienteId", not(hasItem(recente.getId().intValue()))))
                .andExpect(jsonPath("$[?(@.clienteId == %d)].dias".formatted(cliente.getId()), hasItem(30)));
        ler(dono, "/retencao/sumidos?dias=60").andExpect(jsonPath("$[*].clienteId", not(hasItem(cliente.getId().intValue()))));
        ler(dono, "/retencao/sumidos?dias=45").andExpect(status().isUnprocessableContent());
    }

    @Test
    void conviteManualEDoRoboUsamAMesmaChave() throws Exception {
        visitou(cliente, 31);
        String url = "/retencao/sumidos/" + cliente.getId() + "/mensagem";

        chamar(HttpMethod.POST, dono, url, null).andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("SUMIDO"));
        chamar(HttpMethod.POST, dono, url, null).andExpect(status().isConflict());
        retencaoService.enfileirarConvites();

        assertThat(jdbc.queryForObject("select count(*) from mensagem where cliente_id = ?", Long.class, cliente.getId())).isEqualTo(1);
        ler(dono, "/retencao/sumidos").andExpect(jsonPath("$[?(@.clienteId == %d)].avisado".formatted(cliente.getId()), hasItem(true)));

        Cliente naoAceita = clienteQueAceita(false);
        visitou(naoAceita, 40);
        chamar(HttpMethod.POST, dono, "/retencao/sumidos/" + naoAceita.getId() + "/mensagem", null).andExpect(status().isUnprocessableContent());
        Cliente nuncaVeio = clienteQueAceita(true);
        chamar(HttpMethod.POST, dono, "/retencao/sumidos/" + nuncaVeio.getId() + "/mensagem", null).andExpect(status().isUnprocessableContent());
    }

    @Test
    void roboConvidaQuemAcabouDeCruzarOCorteENaoABaseInteira() {
        visitou(cliente, 62);
        Cliente antigo = clienteQueAceita(true);
        visitou(antigo, 200);

        retencaoService.enfileirarConvites();
        retencaoService.enfileirarConvites();

        assertThat(jdbc.queryForList("select chave from mensagem where cliente_id = ?", String.class, cliente.getId()))
                .containsExactly("sumido:" + cliente.getId() + ":" + hoje.minusDays(62) + ":60");
        assertThat(jdbc.queryForObject("select count(*) from mensagem where cliente_id = ?", Long.class, antigo.getId())).isZero();
    }

    @Test
    void lembreteDeVacinaUmaVezPorDoseESoAte7Dias() {
        long thor = pet(cliente, "Thor");
        long dose = vacina(thor, hoje.plusDays(7));
        vacina(pet(cliente, "Longe"), hoje.plusDays(8));
        vacina(pet(cliente, "Atrasado"), hoje.minusDays(1));

        retencaoService.enfileirarLembretesDeVacina();
        retencaoService.enfileirarLembretesDeVacina();

        assertThat(jdbc.queryForList("select chave from mensagem where cliente_id = ?", String.class, cliente.getId()))
                .containsExactly("vacina:" + dose);
        assertThat(mensagem("vacina:" + dose).getTexto()).contains("Marina", "V10", "Thor");
    }

    @Test
    void ninguemRecebeMensagemSobreUmPetQueMorreu() throws Exception {
        long thor = pet(cliente, "Thor");
        vacina(thor, hoje.plusDays(3));
        eutanasia(thor, true); // há 35 dias: seria um "cliente sumido"

        retencaoService.enfileirarLembretesDeVacina();
        retencaoService.enfileirarConvites();

        assertThat(jdbc.queryForObject("select count(*) from mensagem where cliente_id = ?", Long.class, cliente.getId())).isZero();
        ler(dono, "/retencao/sumidos").andExpect(jsonPath("$[*].clienteId", not(hasItem(cliente.getId().intValue()))));
    }

    @Test
    void rascunhoDeEutanasiaNaoTiraOPetDosLembretes() {
        long thor = pet(cliente, "Thor");
        long dose = vacina(thor, hoje.plusDays(3));
        eutanasia(thor, false); // aberto por engano, ou o tutor desistiu

        retencaoService.enfileirarLembretesDeVacina();

        assertThat(mensagemRepository.findByChave("vacina:" + dose)).isPresent();
    }

    @Test
    void conviteCanceladoNaoContaComoAvisado() throws Exception {
        visitou(cliente, 31);
        String url = "/retencao/sumidos/" + cliente.getId() + "/mensagem";
        chamar(HttpMethod.POST, dono, url, null).andExpect(status().isCreated());
        jdbc.update("update mensagem set status = 'CANCELADA', motivo = 'x'");

        ler(dono, "/retencao/sumidos").andExpect(jsonPath("$[?(@.clienteId == %d)].avisado".formatted(cliente.getId()), hasItem(false)));
        chamar(HttpMethod.POST, dono, url, null).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDENTE"));
        assertThat(mensagemRepository.count()).isEqualTo(1);
    }

    // ------------------------------------------------------------------ painel

    @Test
    void painelSomaDivideDescontoEUsaCustoMedio() throws Exception {
        // Um ano só deste teste: nenhum outro grava nada em 2001.
        long unidade = produto("UNIDADE", "10");
        long granel = produto("GRANEL", "20");
        long semCusto = produto("UNIDADE", "10");
        compra(unidade, 10, "4.00");
        compra(unidade, 30, "8.00"); // custo médio ponderado: 7,00
        compra(granel, 5000, "12.00"); // por kg
        venda(null, LocalDateTime.of(2001, 3, 10, 0, 0), unidade, 10, "100.00", "10.00", "2.00");
        venda(null, LocalDateTime.of(2001, 3, 12, 23, 59), granel, 2500, "50.00", "0", "1.00");
        venda(null, LocalDateTime.of(2001, 3, 12, 12, 0), semCusto, 1, "10.00", "0", "0");
        venda(null, LocalDateTime.of(2001, 3, 13, 0, 0), unidade, 1, "10.00", "0", "0"); // já é o dia seguinte
        venda(null, LocalDateTime.of(2001, 3, 9, 10, 0), unidade, 2, "20.00", "0", "0"); // período anterior

        ler(dono, "/painel?de=2001-03-10&ate=2001-03-12").andExpect(status().isOk())
                .andExpect(jsonPath("$.vendas").value(3))
                .andExpect(jsonPath("$.faturamento").value(150.00))
                .andExpect(jsonPath("$.ticketMedio").value(50.00))
                .andExpect(jsonPath("$.taxas").value(3.00))
                .andExpect(jsonPath("$.liquido").value(147.00))
                .andExpect(jsonPath("$.faturamentoAnterior").value(20.00))
                .andExpect(jsonPath("$.porDia", hasSize(3)))
                .andExpect(jsonPath("$.porDia[1].total").value(0))
                .andExpect(jsonPath("$.porOrigem", hasSize(1)))
                .andExpect(jsonPath("$.produtos[0].total").value(90.00)) // com o desconto
                .andExpect(jsonPath("$.produtos[0].custo").value(70.00))
                .andExpect(jsonPath("$.produtos[1].custo").value(30.00)) // 2,5 kg × R$ 12
                .andExpect(jsonPath("$.produtos[2].custo").doesNotExist())
                .andExpect(jsonPath("$.margemProdutos.margem").value(40.00))
                .andExpect(jsonPath("$.margemProdutos.semCusto").value(1));
        ler(dono, "/painel?de=2001-03-12&ate=2001-03-10").andExpect(status().isUnprocessableContent());
        ler(dono, "/painel?de=2001-01-01&ate=2003-01-01").andExpect(status().isUnprocessableContent());
    }

    @Test
    void painelRetencaoEAreaSaoSoDoDono() throws Exception {
        for (Perfil perfil : List.of(Perfil.FUNCIONARIO, Perfil.VETERINARIO, Perfil.CLIENTE)) {
            Usuario outro = criarUsuario(perfil);
            for (String url : List.of("/painel?de=2001-01-01&ate=2001-01-02", "/retencao/sumidos", "/retencao/mensagens", "/entrega/area")) {
                ler(outro, url).andExpect(status().isForbidden());
            }
            chamar(HttpMethod.POST, outro, "/retencao/sumidos/1/mensagem", null).andExpect(status().isForbidden());
            chamar(HttpMethod.POST, outro, "/retencao/mensagens/1/reenviar", null).andExpect(status().isForbidden());
            chamar(HttpMethod.PUT, outro, "/entrega/area/01000", "{\"regiao\":\"X\"}").andExpect(status().isForbidden());
            chamar(HttpMethod.DELETE, outro, "/entrega/area/05815", null).andExpect(status().isForbidden());
        }
        mockMvc.perform(request(HttpMethod.GET, "/entrega/area")).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ área de entrega

    @Test
    void donoEditaAAreaEAConsultaPublicaMuda() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/entrega/cep/04900000")).andExpect(jsonPath("$.atende").value(false));

        chamar(HttpMethod.PUT, dono, "/entrega/area/04900", "{\"regiao\":\"Teste\"}").andExpect(status().isOk());
        chamar(HttpMethod.PUT, dono, "/entrega/area/04900", "{\"regiao\":\"Teste 2\"}").andExpect(status().isOk());
        ler(dono, "/entrega/area").andExpect(jsonPath("$[?(@.cepPrefixo == '04900')].regiao", hasItem("Teste 2")));
        mockMvc.perform(request(HttpMethod.GET, "/entrega/cep/04900000")).andExpect(jsonPath("$.atende").value(true));

        chamar(HttpMethod.PUT, dono, "/entrega/area/049", "{\"regiao\":\"X\"}").andExpect(status().isUnprocessableContent());
        chamar(HttpMethod.PUT, dono, "/entrega/area/04900", "{\"regiao\":\" \"}").andExpect(status().isBadRequest());
        chamar(HttpMethod.DELETE, dono, "/entrega/area/04900", null).andExpect(status().isNoContent());
        chamar(HttpMethod.DELETE, dono, "/entrega/area/04900", null).andExpect(status().isNotFound());
    }
}
