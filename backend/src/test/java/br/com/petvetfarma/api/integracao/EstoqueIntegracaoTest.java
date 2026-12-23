package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EstoqueIntegracaoTest extends IntegracaoBase {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private LoteRepository loteRepository;
    @Autowired private MovimentacaoEstoqueRepository movimentacaoRepository;

    private Usuario dono;
    private Usuario funcionario;
    private Usuario veterinaria;

    @BeforeEach
    void criarEquipe() {
        dono = criarUsuario(Perfil.DONO);
        funcionario = criarUsuario(Perfil.FUNCIONARIO);
        veterinaria = criarUsuario(Perfil.VETERINARIO);
    }

    private long categoriaId(String nome) {
        return jdbc.queryForObject("select id from categoria where nome = ?", Long.class, nome);
    }

    /** Código de barras EAN-13 válido e único para cada teste (o banco é compartilhado). */
    private static String gtinNovo() {
        String base = "200" + String.format("%09d", ThreadLocalRandom.current().nextInt(1_000_000_000));
        int soma = 0;
        for (int i = base.length() - 1, peso = 3; i >= 0; i--, peso = 4 - peso) {
            soma += (base.charAt(i) - '0') * peso;
        }
        return base + (10 - soma % 10) % 10;
    }

    private long cadastrarProduto(String nome, String tipoVenda, String preco, boolean controlaValidade,
                                  String codigo) throws Exception {
        String json = """
                {"nome":"%s","categoriaId":%d,"codigoBarras":%s,"tipoVenda":"%s","preco":%s,
                 "controlaValidade":%s,"estoqueMinimo":5}"""
                .formatted(nome, categoriaId("Medicamentos"), codigo == null ? "null" : "\"" + codigo + "\"",
                        tipoVenda, preco, controlaValidade);
        String resposta = mockMvc.perform(post("/produtos").header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(resposta.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }

    private void entrada(long produtoId, long quantidade, String lote, LocalDate validade, String custo) throws Exception {
        String json = """
                {"produtoId":%d,"quantidade":%d,"lote":%s,"validade":%s,"custoUnitario":%s}"""
                .formatted(produtoId, quantidade, lote == null ? "null" : "\"" + lote + "\"",
                        validade == null ? "null" : "\"" + validade + "\"", custo == null ? "null" : custo);
        mockMvc.perform(post("/estoque/entradas").header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    private String baixaJson(long produtoId, long quantidade) {
        return """
                {"produtoId":%d,"quantidade":%d,"tipo":"PERDA","motivo":"teste"}""".formatted(produtoId, quantidade);
    }

    @Test
    void catalogoEPublicoMasCadastrarExigeDonoOuFuncionario() throws Exception {
        String nome = "Shampoo neutro " + gtinNovo();
        long id = cadastrarProduto(nome, "UNIDADE", "19.90", false, gtinNovo());

        mockMvc.perform(get("/produtos").param("busca", nome))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value(nome))
                .andExpect(jsonPath("$[0].disponivel").value(false));
        mockMvc.perform(get("/categorias")).andExpect(status().isOk());

        String json = """
                {"nome":"X","categoriaId":1,"tipoVenda":"UNIDADE","preco":1}""";
        mockMvc.perform(post("/produtos").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/produtos").header("Authorization", bearer(veterinaria))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());
        // Leitor de código de barras é da equipe: anônimo recebe 401.
        mockMvc.perform(get("/produtos/codigo/7891000000014")).andExpect(status().isUnauthorized());
        assertThat(id).isPositive();
    }

    @Test
    void codigoDeBarrasInvalidoOuRepetidoERecusado() throws Exception {
        String codigo = gtinNovo();
        cadastrarProduto("Coleira " + codigo, "UNIDADE", "10", false, codigo);

        String repetido = """
                {"nome":"Outra","categoriaId":1,"codigoBarras":"%s","tipoVenda":"UNIDADE","preco":1}""".formatted(codigo);
        mockMvc.perform(post("/produtos").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON).content(repetido))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("já existe um produto com esse código de barras"));

        String invalido = repetido.replace(codigo, "7891000000015");
        mockMvc.perform(post("/produtos").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("codigoBarras: código de barras inválido"));
    }

    @Test
    void granelCalculaOPrecoPeloPeso() throws Exception {
        long id = cadastrarProduto("Ração granel " + gtinNovo(), "GRANEL", "24.90", false, null);

        mockMvc.perform(get("/produtos/" + id + "/preco").param("quantidade", "350"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(8.72));
    }

    @Test
    void baixaSegueFefoEOLivroRazaoBateComOsLotes() throws Exception {
        long id = cadastrarProduto("Vermífugo " + gtinNovo(), "UNIDADE", "30", true, null);
        LocalDate hoje = LocalDate.now();
        entrada(id, 10, "TARDE", hoje.plusDays(300), "12.50");
        entrada(id, 4, "CEDO", hoje.plusDays(15), "12.00");

        // Tira 6: os 4 do lote que vence antes (CEDO) e 2 do outro.
        mockMvc.perform(post("/estoque/baixas").header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON).content(baixaJson(id, 6)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldo").value(8))
                .andExpect(jsonPath("$.lotes[0].codigo").value("TARDE"))
                .andExpect(jsonPath("$.lotes[0].quantidade").value(8))
                .andExpect(jsonPath("$.lotes[*].codigo", not(hasItem("CEDO"))));

        // Invariante do livro-razão: soma das movimentações = soma dos lotes.
        assertThat(movimentacaoRepository.somaDoProduto(id)).isEqualTo(loteRepository.saldoDoProduto(id)).isEqualTo(8);

        mockMvc.perform(post("/estoque/baixas").header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON).content(baixaJson(id, 9)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("estoque insuficiente: há 8"));
    }

    @Test
    void custoDeCompraSoApareceParaODono() throws Exception {
        long id = cadastrarProduto("Coleira " + gtinNovo(), "UNIDADE", "30", false, null);
        entrada(id, 3, null, null, "11.40");

        mockMvc.perform(get("/estoque/produtos/" + id).header("Authorization", bearer(dono)))
                .andExpect(jsonPath("$.movimentacoes[0].custoUnitario").value(11.40));
        mockMvc.perform(get("/estoque/produtos/" + id).header("Authorization", bearer(funcionario)))
                .andExpect(jsonPath("$.movimentacoes[0].custoUnitario").value(nullValue()));
    }

    @Test
    void veterinariaConsultaMasNaoMovimentaEClienteNaoVeEstoque() throws Exception {
        long id = cadastrarProduto("Pomada " + gtinNovo(), "UNIDADE", "15", false, null);

        mockMvc.perform(get("/estoque").header("Authorization", bearer(veterinaria))).andExpect(status().isOk());
        mockMvc.perform(post("/estoque/baixas").header("Authorization", bearer(veterinaria))
                        .contentType(MediaType.APPLICATION_JSON).content(baixaJson(id, 1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/estoque").header("Authorization", bearer(criarClienteComConta())))
                .andExpect(status().isForbidden());
    }

    @Test
    void alertaMostraLoteVencendoEProdutoAbaixoDoMinimo() throws Exception {
        String nome = "Colírio " + gtinNovo();
        long id = cadastrarProduto(nome, "UNIDADE", "25", true, null);
        entrada(id, 2, "COL1", LocalDate.now().plusDays(10), null);

        mockMvc.perform(get("/estoque/alertas").param("dias", "30").header("Authorization", bearer(veterinaria)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validade[*].produto", hasItem(nome)))
                // estoque mínimo 5, saldo 2
                .andExpect(jsonPath("$.reposicao[*].nome", hasItem(nome)));
    }

    @Test
    void oBancoRecusaAlterarOuApagarMovimentacao() throws Exception {
        long id = cadastrarProduto("Escova " + gtinNovo(), "UNIDADE", "9", false, null);
        entrada(id, 1, null, null, null);
        Long movimentacao = jdbc.queryForObject(
                "select id from movimentacao_estoque where produto_id = ?", Long.class, id);

        assertThatThrownBy(() -> jdbc.update("update movimentacao_estoque set quantidade = 99 where id = ?", movimentacao))
                .hasMessageContaining("imutável");
        assertThatThrownBy(() -> jdbc.update("delete from movimentacao_estoque where id = ?", movimentacao))
                .hasMessageContaining("imutável");
    }

    /**
     * Duas pessoas tentam tirar 4 de um saldo de 5 ao mesmo tempo. Com a trava pessimista,
     * uma espera a outra: exatamente uma consegue, e o saldo nunca fica negativo.
     */
    @Test
    void baixasSimultaneasNaoDeixamOEstoqueNegativo() throws Exception {
        long id = cadastrarProduto("Ração " + gtinNovo(), "UNIDADE", "100", false, null);
        entrada(id, 5, null, null, null);
        int pessoas = 6;
        CountDownLatch largada = new CountDownLatch(1);
        List<Callable<Integer>> tarefas = new ArrayList<>();
        for (int i = 0; i < pessoas; i++) {
            tarefas.add(() -> {
                largada.await();
                return mockMvc.perform(post("/estoque/baixas").header("Authorization", bearer(funcionario))
                                .contentType(MediaType.APPLICATION_JSON).content(baixaJson(id, 4)))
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
        assertThat(loteRepository.saldoDoProduto(id)).isEqualTo(1);
        assertThat(movimentacaoRepository.somaDoProduto(id)).isEqualTo(1);
    }

    @Test
    void fotoAceitaPngMasRecusaHtmlDisfarcado() throws Exception {
        long id = cadastrarProduto("Brinquedo " + gtinNovo(), "UNIDADE", "12", false, null);
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

        mockMvc.perform(multipart("/produtos/" + id + "/imagem")
                        .file(new MockMultipartFile("arquivo", "foto.png", "image/png", png))
                        .with(r -> { r.setMethod("PUT"); return r; })
                        .header("Authorization", bearer(funcionario)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/produtos/" + id + "/imagem"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(content().bytes(png));
        mockMvc.perform(get("/produtos/" + id)).andExpect(jsonPath("$.temImagem").value(true));

        // Cache com ETag: mesma foto = 304 sem corpo; foto trocada = ETag novo e a foto nova.
        String etag = mockMvc.perform(get("/produtos/" + id + "/imagem")).andReturn().getResponse().getHeader("ETag");
        mockMvc.perform(get("/produtos/" + id + "/imagem").header("If-None-Match", etag))
                .andExpect(status().isNotModified());
        byte[] outroPng = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 9, 9, 9};
        mockMvc.perform(multipart("/produtos/" + id + "/imagem")
                        .file(new MockMultipartFile("arquivo", "foto.png", "image/png", outroPng))
                        .with(r -> { r.setMethod("PUT"); return r; })
                        .header("Authorization", bearer(funcionario)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/produtos/" + id + "/imagem").header("If-None-Match", etag))
                .andExpect(status().isOk())
                .andExpect(content().bytes(outroPng));

        byte[] html = "<html><script>alert(1)</script>".getBytes();
        mockMvc.perform(multipart("/produtos/" + id + "/imagem")
                        .file(new MockMultipartFile("arquivo", "foto.png", "image/png", html))
                        .with(r -> { r.setMethod("PUT"); return r; })
                        .header("Authorization", bearer(funcionario)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("a imagem precisa ser JPEG, PNG ou WebP"));
    }

    @Test
    void produtoInativoSomeDoCatalogoPublicoMasAEquipeVe() throws Exception {
        String nome = "Guia " + gtinNovo();
        long id = cadastrarProduto(nome, "UNIDADE", "40", false, null);
        String json = """
                {"nome":"%s","categoriaId":%d,"tipoVenda":"UNIDADE","preco":40,"ativo":false}"""
                .formatted(nome, categoriaId("Medicamentos"));
        mockMvc.perform(put("/produtos/" + id).header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mockMvc.perform(get("/produtos/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/produtos/" + id + "/preco").param("quantidade", "1")).andExpect(status().isNotFound());
        mockMvc.perform(get("/produtos/" + id + "/imagem")).andExpect(status().isNotFound());
        mockMvc.perform(get("/produtos").param("busca", nome).param("incluirInativos", "true"))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/produtos").param("busca", nome).param("incluirInativos", "true")
                        .header("Authorization", bearer(funcionario)))
                .andExpect(jsonPath("$[0].nome").value(nome));
    }

    @Test
    void estoqueMinimoSoParaAEquipeEVencidoNaoContaComoDisponivel() throws Exception {
        String nome = "Colírio " + gtinNovo();
        long id = cadastrarProduto(nome, "UNIDADE", "25", true, null);
        mockMvc.perform(get("/produtos/" + id))
                .andExpect(jsonPath("$.estoqueMinimo").value(nullValue()))
                .andExpect(jsonPath("$.disponivel").value(false));
        mockMvc.perform(get("/produtos/" + id).header("Authorization", bearer(funcionario)))
                .andExpect(jsonPath("$.estoqueMinimo").value(5));

        String vencido = "{\"produtoId\":%d,\"tipo\":\"%s\",\"quantidade\":2,\"lote\":\"CL1\",\"validade\":\"%s\",\"motivo\":\"recontagem\"}";
        LocalDate passada = LocalDate.now().minusDays(3);
        // Compra com validade passada é recusada...
        mockMvc.perform(post("/estoque/entradas").header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON).content(vencido.formatted(id, "ENTRADA", passada)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("a validade já passou, confira a data"));
        // ...mas a recontagem pode lançar unidades de um lote vencido, para depois darem baixa como perda.
        mockMvc.perform(post("/estoque/entradas").header("Authorization", bearer(funcionario))
                        .contentType(MediaType.APPLICATION_JSON).content(vencido.formatted(id, "AJUSTE_POSITIVO", passada)))
                .andExpect(status().isCreated());

        // Tem saldo, mas só vencido: no catálogo aparece esgotado.
        mockMvc.perform(get("/produtos/" + id)).andExpect(jsonPath("$.disponivel").value(false));
        mockMvc.perform(get("/estoque/alertas").header("Authorization", bearer(funcionario)))
                .andExpect(jsonPath("$.validade[?(@.produtoId == " + id + ")].tipoVenda").value(hasItem("UNIDADE")));

        entrada(id, 1, "CL2", LocalDate.now().plusDays(60), null);
        mockMvc.perform(get("/produtos/" + id)).andExpect(jsonPath("$.disponivel").value(true));
    }
}
