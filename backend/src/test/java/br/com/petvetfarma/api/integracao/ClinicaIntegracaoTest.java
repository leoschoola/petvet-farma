package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Clínica no PostgreSQL real: prontuário, posse, trava otimista, termos, vacinas, exames e receita no balcão. */
class ClinicaIntegracaoTest extends IntegracaoBase {

    private static final String SOAP = """
            "queixa":"coceira","subjetivo":"coça há 3 dias","objetivo":"pele avermelhada","pesoKg":12.5,"temperatura":38.5,
            "avaliacao":"dermatite","plano":"banho terapêutico","proximosPassos":"rever em 10 dias\"""";

    @Autowired private JdbcTemplate jdbc;

    private Usuario vet;
    private Usuario dono;
    private Usuario funcionario;
    private Cliente tutor;
    private long petId;

    @BeforeEach
    void preparar() throws Exception {
        vet = criarUsuario(Perfil.VETERINARIO);
        dono = criarUsuario(Perfil.DONO);
        funcionario = criarUsuario(Perfil.FUNCIONARIO);
        tutor = criarClienteComConta();
        petId = criarPet(tutor, "CAO");
    }

    // ------------------------------------------------------------------ prontuário

    @Test
    void rascunhoAssinaturaEAdendo() throws Exception {
        long id = abrir(petId, "CONSULTA");
        assinar(vet, id, 0).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("preencha a avaliação e o plano antes de assinar"));
        salvar(vet, id, 0, SOAP).andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(1));
        postar(vet, "/atendimentos/" + id + "/adendos", "{\"texto\":\"antes da hora\"}")
                .andExpect(status().isUnprocessableContent());
        assinar(vet, id, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSINADO"))
                .andExpect(jsonPath("$.crmv").value("CRMV-SP 1"))
                .andExpect(jsonPath("$.podeEditar").value(false));

        salvar(vet, id, 2, SOAP).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("prontuário assinado não muda: registre um adendo"));
        postar(vet, "/atendimentos/" + id + "/adendos", "{\"texto\":\"resultado do exame: normal\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.adendos", hasSize(1)))
                .andExpect(jsonPath("$.adendos[0].crmv").value("CRMV-SP 1"));
    }

    @Test
    void bancoRecusaMudarOuApagarProntuarioAssinadoMesmoComSqlDireto() throws Exception {
        long produto = produto(true, false);
        long id = assinado(petId, SOAP + receita(produto, 1, null));

        assertThatThrownBy(() -> jdbc.update("update atendimento set avaliacao = 'outra' where id = ?", id))
                .hasMessageContaining("prontuário assinado não muda");
        assertThatThrownBy(() -> jdbc.update("delete from atendimento where id = ?", id))
                .hasMessageContaining("não pode ser apagado");
        assertThatThrownBy(() -> jdbc.update("update prescricao_item set quantidade = 99 where atendimento_id = ?", id))
                .hasMessageContaining("não muda");
    }

    @Test
    void abaDesatualizadaRecebe409ENaoApagaOQueAOutraEscreveu() throws Exception {
        long id = abrir(petId, "CONSULTA");
        salvar(vet, id, 0, "\"queixa\":\"aba 1\"").andExpect(status().isOk());
        salvar(vet, id, 0, "\"queixa\":\"aba 2\"").andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("o rascunho mudou em outra tela: recarregue para não perder nada"));
        ler(vet, "/atendimentos/" + id).andExpect(jsonPath("$.queixa").value("aba 1"));
    }

    @Test
    void mudarSoAReceitaTambemSobeAVersao() throws Exception {
        long produto = produto(true, false);
        long id = abrir(petId, "CONSULTA");
        salvar(vet, id, 0, "\"queixa\":\"igual\"" + receita(produto, 1, null)).andExpect(jsonPath("$.versao").value(1));
        salvar(vet, id, 1, "\"queixa\":\"igual\"" + receita(produto, 2, null))
                .andExpect(jsonPath("$.versao").value(2))
                .andExpect(jsonPath("$.prescricoes", hasSize(1)))
                .andExpect(jsonPath("$.prescricoes[0].quantidade").value(2));
    }

    @Test
    void duasGravacoesSimultaneasDaMesmaVersaoSoUmaVence() throws Exception {
        long id = abrir(petId, "CONSULTA");
        List<Integer> status = simultaneas(4, i -> salvar(vet, id, 0, "\"queixa\":\"gravação " + i + "\"")
                .andReturn().getResponse().getStatus());
        assertThat(status).containsOnlyOnce(200).containsOnly(200, 409);
    }

    @Test
    void quemVeOQueNoProntuario() throws Exception {
        long rascunho = abrir(petId, "CONSULTA");
        long assinado = assinado(petId, SOAP);
        Usuario outraVet = criarUsuario(Perfil.VETERINARIO);
        Cliente outroTutor = criarClienteComConta();

        // Balcão e dono: fora do conteúdo clínico.
        for (Usuario u : List.of(funcionario, dono)) {
            ler(u, "/atendimentos/" + assinado).andExpect(status().isForbidden());
            ler(u, "/atendimentos/" + assinado + "/pdf").andExpect(status().isForbidden());
            ler(u, "/pets/" + petId + "/ficha").andExpect(status().isForbidden());
            ler(u, "/pets/" + petId + "/vacinas").andExpect(status().isOk());
        }
        // Tutor: só o assinado do próprio pet.
        ler(tutor.getUsuario(), "/atendimentos/" + assinado).andExpect(status().isOk());
        ler(tutor.getUsuario(), "/atendimentos/" + rascunho).andExpect(status().isNotFound());
        ler(tutor.getUsuario(), "/pets/" + petId + "/prontuario").andExpect(jsonPath("$", hasSize(1)));
        ler(tutor.getUsuario(), "/pets/" + petId + "/ficha").andExpect(status().isForbidden());
        for (String url : List.of("/atendimentos/" + assinado, "/atendimentos/" + assinado + "/pdf",
                "/atendimentos/" + assinado + "/declaracao", "/pets/" + petId + "/prontuario", "/pets/" + petId + "/vacinas")) {
            ler(outroTutor.getUsuario(), url).andExpect(status().isForbidden());
        }
        // Outra veterinária lê, mas não edita nem assina o rascunho da colega.
        ler(outraVet, "/atendimentos/" + rascunho).andExpect(status().isOk()).andExpect(jsonPath("$.podeEditar").value(false));
        salvar(outraVet, rascunho, 0, SOAP).andExpect(status().isForbidden());
        assinar(outraVet, rascunho, 0).andExpect(status().isForbidden());
        mockMvc.perform(get("/atendimentos/" + assinado)).andExpect(status().isUnauthorized());
    }

    @Test
    void fichaDoTopoEBuscaDaVeterinaria() throws Exception {
        mockMvc.perform(put("/pets/" + petId + "/ficha-clinica").header("Authorization", bearer(vet))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"alergias\":\"dipirona\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.alergias").value("dipirona"));
        // Outra tela, que abriu a ficha antes da alergia, não apaga a alergia.
        mockMvc.perform(put("/pets/" + petId + "/ficha-clinica").header("Authorization", bearer(vet))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pendencias\":\"raio-X\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/pets/" + petId + "/ficha-clinica").header("Authorization", bearer(vet))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alergias\":\"dipirona\",\"pendencias\":\"raio-X\",\"versao\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.versao").value(1));
        ler(vet, "/pets/" + petId + "/ficha").andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas.alergias").value("dipirona"))
                .andExpect(jsonPath("$.pet.id").value(petId));
        ler(vet, "/clinica/pets?busca=" + tutor.getCpf()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(petId));
    }

    // ------------------------------------------------------------------ termos

    @Test
    void cirurgiaSoComTermoAssinadoDoMesmoPetETipo() throws Exception {
        long id = abrir(petId, "CIRURGIA");
        String erro = "cirurgia só com o termo de consentimento assinado pelo tutor";
        salvar(vet, id, 0, SOAP).andExpect(status().isOk());
        assinar(vet, id, 1).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.mensagem").value(erro));

        postar(vet, "/pets/" + petId + "/termos", termo("CIRURGIA", "RECUSADO", "")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("na recusa, informe as duas testemunhas"));
        long recusado = id(postar(vet, "/pets/" + petId + "/termos",
                termo("CIRURGIA", "RECUSADO", ",\"testemunha1\":\"Bia\",\"testemunha2\":\"Caio\"")).andExpect(status().isCreated()));
        salvar(vet, id, 1, SOAP + ",\"termoId\":" + recusado).andExpect(status().isOk());
        assinar(vet, id, 2).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.mensagem").value(erro));

        long deOutroPet = id(postar(vet, "/pets/" + criarPet(tutor, "GATO") + "/termos", termo("CIRURGIA", "ASSINADO", "")));
        salvar(vet, id, 2, SOAP + ",\"termoId\":" + deOutroPet).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("o termo é de outro pet"));

        long assinado = id(postar(vet, "/pets/" + petId + "/termos", termo("CIRURGIA", "ASSINADO", "")));
        salvar(vet, id, 2, SOAP + ",\"termoId\":" + assinado).andExpect(status().isOk());
        assinar(vet, id, 3).andExpect(status().isOk());

        // O mesmo termo não autoriza uma segunda cirurgia.
        long outra = abrir(petId, "CIRURGIA");
        salvar(vet, outra, 0, SOAP + ",\"termoId\":" + assinado).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("este termo já foi usado em outro atendimento: registre um novo"));
        ler(vet, "/termos?busca=" + tutor.getCpf()).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));
        ler(funcionario, "/termos").andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ vacinas

    @Test
    void vacinaValidaEspecieEDatasESoALembraADoseMaisRecente() throws Exception {
        LocalDate hoje = LocalDate.now();
        postar(vet, "/pets/" + petId + "/vacinas", vacina("V4", hoje, null)).andExpect(status().isUnprocessableContent());
        postar(vet, "/pets/" + petId + "/vacinas", vacina("V10", hoje.plusDays(1), null)).andExpect(status().isUnprocessableContent());
        postar(vet, "/pets/" + petId + "/vacinas", vacina("V10", hoje, hoje)).andExpect(status().isUnprocessableContent());
        postar(funcionario, "/pets/" + petId + "/vacinas", vacina("V10", hoje, null)).andExpect(status().isForbidden());

        postar(vet, "/pets/" + petId + "/vacinas", vacina("V10", hoje.minusDays(360), null)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.proximaDose").value(hoje.plusDays(5).toString()));
        assertThat(lembretes()).isEqualTo(1);
        // Tomou o reforço: a dose antiga sai do lembrete.
        postar(vet, "/pets/" + petId + "/vacinas", vacina("V10", hoje, null)).andExpect(status().isCreated());
        assertThat(lembretes()).isZero();
        ler(tutor.getUsuario(), "/pets/" + petId + "/vacinas").andExpect(jsonPath("$", hasSize(2)));
        ler(funcionario, "/vacinas/proximas?dias=500").andExpect(status().isUnprocessableContent());
        ler(tutor.getUsuario(), "/vacinas/proximas").andExpect(status().isForbidden());
    }

    @Test
    void vacinaErradaEAnuladaEV10RenovaAV8() throws Exception {
        LocalDate hoje = LocalDate.now();
        postar(vet, "/pets/" + petId + "/vacinas", vacina("V8", hoje.minusDays(360), null)).andExpect(status().isCreated());
        assertThat(lembretes()).isEqualTo(1);
        long v10 = id(postar(vet, "/pets/" + petId + "/vacinas", vacina("V10", hoje, null)).andExpect(jsonPath("$.vigente").value(true)));
        assertThat(lembretes()).isZero();

        String url = "/vacinas/" + v10 + "/anular";
        postar(funcionario, url, "{\"motivo\":\"engano\"}").andExpect(status().isForbidden());
        postar(vet, url, "{\"motivo\":\" \"}").andExpect(status().isBadRequest());
        postar(vet, url, "{\"motivo\":\"era outro pet\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.motivoAnulacao").value("era outro pet"));
        postar(vet, url, "{\"motivo\":\"de novo\"}").andExpect(status().isConflict());
        assertThat(lembretes()).isEqualTo(1); // a V8 volta a valer
        ler(tutor.getUsuario(), "/pets/" + petId + "/vacinas").andExpect(jsonPath("$", hasSize(1)));
        ler(vet, "/pets/" + petId + "/ficha").andExpect(jsonPath("$.vacinas", hasSize(2)));
    }

    @Test
    void petDesativadoMantemOProntuarioERascunhoAindaEAssinado() throws Exception {
        long id = abrir(petId, "CONSULTA");
        salvar(vet, id, 0, SOAP).andExpect(status().isOk());
        jdbc.update("update pet set ativo = false where id = ?", petId);
        ler(vet, "/pets/" + petId + "/ficha").andExpect(status().isOk());
        assinar(vet, id, 1).andExpect(status().isOk());
        ler(tutor.getUsuario(), "/pets/" + petId + "/prontuario").andExpect(jsonPath("$", hasSize(1)));
        postar(vet, "/pets/" + petId + "/atendimentos", "{\"tipo\":\"CONSULTA\"}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void renomearProdutoNaoMudaAReceitaAssinada() throws Exception {
        long produto = produto(true, false);
        long id = assinado(petId, SOAP + receita(produto, 1, null));
        String antes = JsonPath.read(ler(vet, "/atendimentos/" + id).andReturn().getResponse().getContentAsString(), "$.prescricoes[0].produto");
        jdbc.update("update produto set nome = 'Outro nome 50 mg' where id = ?", produto);
        ler(vet, "/atendimentos/" + id).andExpect(jsonPath("$.prescricoes[0].produto").value(antes));
    }

    private int lembretes() throws Exception {
        String json = ler(funcionario, "/vacinas/proximas?dias=30").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Object> doPet = JsonPath.read(json, "$[?(@.petId == " + petId + ")]");
        return doPet.size();
    }

    // ------------------------------------------------------------------ exames

    @Test
    void exameChegaAoDonoSoAssinadoEEntraNaMargemSoConferido() throws Exception {
        String nome = "Parceiro " + UUID.randomUUID();
        long parceiro = id(postar(dono, "/parceiros", "{\"nome\":\"" + nome + "\"}").andExpect(status().isCreated()));
        postar(dono, "/parceiros", "{\"nome\":\"" + nome.toUpperCase() + "\"}").andExpect(status().isConflict());
        postar(vet, "/parceiros", "{\"nome\":\"x\"}").andExpect(status().isForbidden());

        long id = abrir(petId, "CONSULTA");
        String json = salvar(vet, id, 0, SOAP + ",\"exames\":[{\"exameTipoId\":1,\"parceiroId\":" + parceiro + "}]")
                .andExpect(status().isOk()).andExpect(jsonPath("$.exames", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long exame = ((Number) JsonPath.read(json, "$.exames[0].id")).longValue();
        String conferir = "{\"parceiroId\":" + parceiro + ",\"custo\":120.00}";
        postar(dono, "/exames/" + exame + "/conferir", conferir).andExpect(status().isNotFound());

        assinar(vet, id, 1).andExpect(status().isOk());
        assertThat(margemDe(nome)).isEmpty();
        postar(vet, "/exames/" + exame + "/conferir", conferir).andExpect(status().isForbidden());
        postar(dono, "/exames/" + exame + "/conferir", conferir).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFERIDO"));
        postar(dono, "/exames/" + exame + "/conferir", conferir).andExpect(status().isUnprocessableContent());
        assertThat(margemDe(nome)).containsExactly(60.0);
    }

    private List<Double> margemDe(String parceiro) throws Exception {
        LocalDate hoje = LocalDate.now();
        String json = ler(dono, "/exames/margem?de=" + hoje.minusDays(1) + "&ate=" + hoje.plusDays(1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.porParceiro[?(@.parceiro == '" + parceiro + "')].margem");
    }

    // ------------------------------------------------------------------ receita no balcão

    @Test
    void controladoSoSaiComAReceitaESoUmaVez() throws Exception {
        long produto = produto(true, true);
        postar(funcionario, "/estoque/entradas", "{\"produtoId\":" + produto + ",\"quantidade\":10}").andExpect(status().isCreated());
        abrirCaixa();

        long rascunho = abrir(petId, "CONSULTA");
        salvar(vet, rascunho, 0, SOAP + receita(produto, 2, null)).andExpect(status().isUnprocessableContent());
        salvar(vet, rascunho, 0, SOAP + receita(produto, 2, "MAPA-123")).andExpect(status().isOk());
        ler(funcionario, "/clientes/" + tutor.getId() + "/receitas").andExpect(jsonPath("$", hasSize(0)));
        assinar(vet, rascunho, 1).andExpect(status().isOk());

        String json = ler(funcionario, "/clientes/" + tutor.getId() + "/receitas").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].vendida").value(false))
                .andExpect(jsonPath("$[0].numeroNotificacao").value("MAPA-123"))
                .andExpect(jsonPath("$[0].avaliacao").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long receita = ((Number) JsonPath.read(json, "$[0].prescricaoItemId")).longValue();
        ler(tutor.getUsuario(), "/clientes/" + tutor.getId() + "/receitas").andExpect(status().isForbidden());

        // "Conferi a receita" no papel não basta para controlado.
        postar(funcionario, "/vendas", """
                {"clienteId":%d,"itens":[{"produtoId":%d,"quantidade":1,"receitaConferida":true}],"formaPagamento":"PIX"}"""
                .formatted(tutor.getId(), produto)).andExpect(status().isUnprocessableContent());
        vender(tutor.getId(), produto, 3, receita).andExpect(status().isUnprocessableContent());
        vender(criarClienteComConta().getId(), produto, 2, receita).andExpect(status().isUnprocessableContent());

        List<Integer> status = simultaneas(3, i -> vender(tutor.getId(), produto, 2, receita)
                .andReturn().getResponse().getStatus());
        assertThat(status).containsOnlyOnce(201).containsOnly(201, 409);
        ler(funcionario, "/clientes/" + tutor.getId() + "/receitas").andExpect(jsonPath("$[0].vendida").value(true));
    }

    @Test
    void receitaAntigaSemNotificacaoNaoServeSeOProdutoVirouControlado() throws Exception {
        long produto = produto(true, false);
        postar(funcionario, "/estoque/entradas", "{\"produtoId\":" + produto + ",\"quantidade\":5}").andExpect(status().isCreated());
        abrirCaixa();
        assinado(petId, SOAP + receita(produto, 1, null));
        jdbc.update("update produto set controlado = true where id = ?", produto);
        String json = ler(funcionario, "/clientes/" + tutor.getId() + "/receitas").andReturn().getResponse().getContentAsString();
        long receita = ((Number) JsonPath.read(json, "$[0].prescricaoItemId")).longValue();
        vender(tutor.getId(), produto, 1, receita).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("a receita não tem o número da notificação (MAPA): peça uma nova à veterinária"));
    }

    @Test
    void soODonoTiraUmProdutoDosControlados() throws Exception {
        long produto = produto(true, true);
        String semControle = """
                {"nome":"Remédio %s","categoriaId":1,"tipoVenda":"UNIDADE","preco":10,"exigeReceita":true,
                 "controlaValidade":false%s}""";
        String nome = UUID.randomUUID().toString();
        editar(funcionario, produto, semControle.formatted(nome, ",\"controlado\":false")).andExpect(status().isForbidden());
        editar(funcionario, produto, semControle.formatted(nome, "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.controlado").value(true)); // campo ausente mantém
        editar(dono, produto, semControle.formatted(nome, ",\"controlado\":false")).andExpect(status().isOk())
                .andExpect(jsonPath("$.controlado").value(false));
    }

    private ResultActions editar(Usuario quem, long produto, String json) throws Exception {
        return mockMvc.perform(put("/produtos/" + produto).header("Authorization", bearer(quem))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void produtoControladoPrecisaExigirReceita() throws Exception {
        postar(funcionario, "/produtos", """
                {"nome":"Produto %s","categoriaId":1,"tipoVenda":"UNIDADE","preco":10,"exigeReceita":false,
                 "controlaValidade":false,"controlado":true}""".formatted(UUID.randomUUID()))
                .andExpect(status().isUnprocessableContent());
    }

    // ------------------------------------------------------------------ PDFs

    @Test
    void documentosSaemEmPdf() throws Exception {
        long id = assinado(petId, SOAP);
        long termo = id(postar(vet, "/pets/" + petId + "/termos", termo("ANESTESIA", "ASSINADO", "")));
        ehPdf(ler(vet, "/atendimentos/" + id + "/pdf"));
        ehPdf(ler(tutor.getUsuario(), "/atendimentos/" + id + "/pdf"));
        ehPdf(ler(tutor.getUsuario(), "/atendimentos/" + id + "/declaracao"));
        ehPdf(ler(funcionario, "/atendimentos/" + id + "/declaracao"));
        ehPdf(ler(vet, "/termos/" + termo + "/pdf"));
        ehPdf(ler(vet, "/termos/modelo?petId=" + petId + "&tipo=CIRURGIA"));

        long rascunho = abrir(petId, "RETORNO");
        ler(vet, "/atendimentos/" + rascunho + "/pdf").andExpect(status().isUnprocessableContent());
        ler(funcionario, "/atendimentos/" + rascunho + "/declaracao").andExpect(status().isUnprocessableContent());
        ler(tutor.getUsuario(), "/atendimentos/" + rascunho + "/declaracao").andExpect(status().isNotFound());
        ler(vet, "/atendimentos/" + rascunho).andExpect(jsonPath("$.assinadoEm").value(nullValue()));
    }

    private static void ehPdf(ResultActions resposta) throws Exception {
        byte[] corpo = resposta.andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(corpo, 0, 5)).isEqualTo("%PDF-");
    }

    // ------------------------------------------------------------------ apoio

    private interface Chamada {
        int executar(int i) throws Exception;
    }

    private static List<Integer> simultaneas(int n, Chamada chamada) throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        List<Integer> status = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(n)) {
            List<Future<Integer>> futuros = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int numero = i;
                futuros.add(executor.submit(() -> {
                    largada.await();
                    return chamada.executar(numero);
                }));
            }
            largada.countDown();
            for (Future<Integer> f : futuros) {
                status.add(f.get());
            }
        }
        return status;
    }

    private ResultActions postar(Usuario quem, String url, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", bearer(quem))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions ler(Usuario quem, String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", bearer(quem)));
    }

    private static long id(ResultActions resposta) throws Exception {
        return ((Number) JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long criarPet(Cliente cliente, String especie) {
        return jdbc.queryForObject("""
                insert into pet (cliente_id, nome, especie, raca_id, sexo, data_nascimento, castrado, ativo, criado_em)
                values (?, 'Pet Teste', ?, (select min(id) from raca where especie = ?), 'MACHO', date '2020-01-01', true, true, now())
                returning id""", Long.class, cliente.getId(), especie, especie);
    }

    private long produto(boolean exigeReceita, boolean controlado) throws Exception {
        return id(postar(funcionario, "/produtos", """
                {"nome":"Produto %s","categoriaId":1,"tipoVenda":"UNIDADE","preco":10,"exigeReceita":%s,
                 "controlaValidade":false,"controlado":%s}""".formatted(UUID.randomUUID(), exigeReceita, controlado))
                .andExpect(status().isCreated()));
    }

    private long abrir(long pet, String tipo) throws Exception {
        return id(postar(vet, "/pets/" + pet + "/atendimentos", "{\"tipo\":\"" + tipo + "\"}").andExpect(status().isCreated()));
    }

    private ResultActions salvar(Usuario quem, long id, long versao, String campos) throws Exception {
        return mockMvc.perform(put("/atendimentos/" + id).header("Authorization", bearer(quem))
                .contentType(MediaType.APPLICATION_JSON).content("{\"versao\":" + versao + "," + campos + "}"));
    }

    private ResultActions assinar(Usuario quem, long id, long versao) throws Exception {
        return postar(quem, "/atendimentos/" + id + "/assinar", "{\"versao\":" + versao + "}");
    }

    private long assinado(long pet, String campos) throws Exception {
        long id = abrir(pet, "CONSULTA");
        salvar(vet, id, 0, campos).andExpect(status().isOk());
        assinar(vet, id, 1).andExpect(status().isOk());
        return id;
    }

    private static String receita(long produto, int quantidade, String notificacao) {
        return ",\"prescricoes\":[{\"produtoId\":%d,\"quantidade\":%d,\"posologia\":\"1 ao dia\",\"numeroNotificacao\":%s}]"
                .formatted(produto, quantidade, notificacao == null ? "null" : "\"" + notificacao + "\"");
    }

    private static String termo(String tipo, String status, String extra) {
        return """
                {"tipo":"%s","procedimento":"castração","riscos":"anestesia","status":"%s","responsavelNome":"Tutor Teste"%s}"""
                .formatted(tipo, status, extra);
    }

    private static String vacina(String tipo, LocalDate aplicada, LocalDate proxima) {
        return "{\"tipo\":\"%s\",\"aplicadaEm\":\"%s\",\"proximaDose\":%s}"
                .formatted(tipo, aplicada, proxima == null ? "null" : "\"" + proxima + "\"");
    }

    private ResultActions vender(long clienteId, long produto, int quantidade, long receita) throws Exception {
        return postar(funcionario, "/vendas", """
                {"clienteId":%d,"itens":[{"produtoId":%d,"quantidade":%d,"prescricaoItemId":%d}],"formaPagamento":"PIX"}"""
                .formatted(clienteId, produto, quantidade, receita));
    }

    private void abrirCaixa() throws Exception {
        jdbc.update("""
                update caixa set status = 'FECHADO', fechado_em = now(), fechado_por = aberto_por,
                       valor_esperado = 0, valor_contado = 0, diferenca = 0
                where status = 'ABERTO'""");
        postar(funcionario, "/caixa/abrir", "{\"valorAbertura\":100.00}").andExpect(status().isCreated());
    }
}
