package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Exclusão de cadastro (LGPD), troca de senha e cabeçalhos de segurança, no PostgreSQL real. */
class PrivacidadeSegurancaIntegracaoTest extends IntegracaoBase {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transacao;

    private ResultActions chamar(HttpMethod metodo, String token, String url, String json) throws Exception {
        var requisicao = request(metodo, url).header("Authorization", token);
        return mockMvc.perform(json == null ? requisicao : requisicao.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions excluir(String token, Cliente cliente, String senha) throws Exception {
        return chamar(HttpMethod.POST, token, "/clientes/" + cliente.getId() + "/anonimizacao", "{\"senha\":\"" + senha + "\"}");
    }

    private ResultActions trocar(String token, String atual, String nova) throws Exception {
        return chamar(HttpMethod.PUT, token, "/auth/senha", "{\"senhaAtual\":\"" + atual + "\",\"novaSenha\":\"" + nova + "\"}");
    }

    private long pet(Cliente tutor, String nome) {
        return jdbc.queryForObject("""
                insert into pet (cliente_id, nome, especie, raca_id, sexo, data_nascimento, castrado, ativo, criado_em)
                select ?, ?, 'CAO', min(id), 'MACHO', date '2020-01-01', true, true, now() from raca where especie = 'CAO' returning id""",
                Long.class, tutor.getId(), nome);
    }

    private long atendimentoAssinado(long pet, Usuario vet, String tutor) {
        return jdbc.queryForObject("""
                insert into atendimento (pet_id, veterinario_id, tipo, status, avaliacao, plano, proximos_passos, iniciado_em, atualizado_em,
                    assinado_em, crmv_assinatura, paciente_nome, paciente_descricao, tutor_nome)
                values (?, ?, 'CONSULTA', 'ASSINADO', 'ok', 'ok', 'ok', now(), now(), now(), 'CRMV-SP 1', 'Rex', 'cão', ?) returning id""",
                Long.class, pet, vet.getId(), tutor);
    }

    private long pedido(Cliente cliente, String status) {
        return jdbc.queryForObject("""
                insert into pedido (cliente_id, tipo, status, subtotal, frete, total, credito_usado, pago_online, metodo_online, cobranca_id,
                    endereco_entrega, criado_em, atualizado_em)
                values (?, 'ENTREGA', ?, 10, 5, 15, 0, 15, 'PIX', 'x', 'Rua A, 1 - Bairro', now(), now()) returning id""",
                Long.class, cliente.getId(), status);
    }

    private void mensagem(Cliente cliente, String status) {
        jdbc.update("""
                insert into mensagem (cliente_id, tipo, chave, texto, status, proxima_tentativa_em, expira_em, criado_em, enviada_em)
                values (?, 'PEDIDO', ?, 'Oi, Cliente Teste!', ?, now() + interval '1 day', now() + interval '2 days', now(),
                        case when ? = 'ENVIADA' then now() end)""", cliente.getId(), UUID.randomUUID().toString(), status, status);
    }

    // ---------------------------------------------------------------- exclusão

    @Test
    void exclusaoLimpaTodasAsTabelasEPreservaVendasEProntuario() throws Exception {
        Cliente cliente = criarClienteComConta();
        Usuario conta = cliente.getUsuario();
        Usuario vet = criarUsuario(Perfil.VETERINARIO);
        String token = bearer(cliente);
        String nomePet = "Rex" + UUID.randomUUID().toString().substring(0, 8);
        long pet = pet(cliente, nomePet);
        long atendimento = atendimentoAssinado(pet, vet, "Cliente Teste");
        long pedido = pedido(cliente, "ENTREGUE");
        mensagem(cliente, "ENVIADA");
        mensagem(cliente, "PENDENTE");
        jdbc.update("insert into notificacao (usuario_id, texto, criado_em) values (?, 'Oi, Cliente Teste', now())", conta.getId());

        excluir(token, cliente, SENHA).andExpect(status().isNoContent());

        Map<String, Object> linha = jdbc.queryForMap("select * from cliente where id = ?", cliente.getId());
        assertThat(linha).containsEntry("nome", "Cadastro removido").containsEntry("cpf", null).containsEntry("telefone", null)
                .containsEntry("logradouro", null).containsEntry("usuario_id", null).containsEntry("anonimizado_por", conta.getId());
        assertThat(jdbc.queryForMap("select nome, email, ativo from usuario where id = ?", conta.getId()))
                .containsEntry("nome", "Cadastro removido").containsEntry("ativo", false)
                .hasEntrySatisfying("email", e -> assertThat((String) e).endsWith("@anonimizado.invalid"));
        assertThat(jdbc.queryForMap("select endereco_entrega, total from pedido where id = ?", pedido))
                .containsEntry("endereco_entrega", "endereço removido");
        assertThat(jdbc.queryForList("select texto from mensagem where cliente_id = ?", String.class, cliente.getId()))
                .containsOnly("texto removido");
        assertThat(jdbc.queryForList("select status from mensagem where cliente_id = ?", String.class, cliente.getId()))
                .containsExactlyInAnyOrder("ENVIADA", "CANCELADA");
        assertThat(jdbc.queryForObject("select count(*) from notificacao where usuario_id = ?", Long.class, conta.getId())).isZero();

        // O token e a senha pararam de valer na hora.
        chamar(HttpMethod.GET, token, "/auth/eu", null).andExpect(status().isUnauthorized());
        chamar(HttpMethod.POST, "", "/auth/login", "{\"email\":\"" + conta.getEmail() + "\",\"senha\":\"" + SENHA + "\"}")
                .andExpect(status().isUnauthorized());

        // A veterinária ainda acha o pet e lê o prontuário assinado, com o tutor da época.
        String daVet = bearer(vet);
        chamar(HttpMethod.GET, daVet, "/clinica/pets?busca=" + nomePet, null).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ativo").value(false)).andExpect(jsonPath("$[0].tutor").value("Cadastro removido"))
                .andExpect(jsonPath("$[0].tutorTelefone").doesNotExist());
        chamar(HttpMethod.GET, daVet, "/atendimentos/" + atendimento, null).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select tutor_nome from atendimento where id = ?", String.class, atendimento)).isEqualTo("Cliente Teste");

        // Para o resto da loja, o cliente não existe mais.
        String doDono = bearer(criarUsuario(Perfil.DONO));
        chamar(HttpMethod.GET, doDono, "/clientes/" + cliente.getId(), null).andExpect(status().isNotFound());
        chamar(HttpMethod.GET, doDono, "/clientes?busca=Cadastro removido", null).andExpect(jsonPath("$", hasSize(0)));
        excluir(doDono, cliente, SENHA).andExpect(status().isNotFound());
    }

    @Test
    void oMesmoCpfPodeSeCadastrarDeNovo() throws Exception {
        Cliente cliente = criarClienteComConta();
        String cpf = cliente.getCpf();
        excluir(bearer(cliente), cliente, SENHA).andExpect(status().isNoContent());

        chamar(HttpMethod.POST, bearer(criarUsuario(Perfil.FUNCIONARIO)), "/clientes",
                "{\"nome\":\"Voltou\",\"cpf\":\"%s\",\"telefone\":\"11912345678\",\"endereco\":%s}".formatted(cpf, enderecoJson()))
                .andExpect(status().isCreated());
    }

    @Test
    void soOProprioClienteOuODonoExcluem() throws Exception {
        Cliente cliente = criarClienteComConta();

        excluir(bearer(criarClienteComConta()), cliente, SENHA).andExpect(status().isForbidden());
        excluir(bearer(criarUsuario(Perfil.FUNCIONARIO)), cliente, SENHA).andExpect(status().isForbidden());
        excluir(bearer(criarUsuario(Perfil.VETERINARIO)), cliente, SENHA).andExpect(status().isForbidden());
        excluir(bearer(criarUsuario(Perfil.DONO)), cliente, "senha-errada").andExpect(status().is(422))
                .andExpect(jsonPath("$.mensagem").value("senha incorreta"));
        excluir(bearer(criarUsuario(Perfil.DONO)), cliente, SENHA).andExpect(status().isNoContent());
    }

    @Test
    void pedidoEmAndamentoImpede() throws Exception {
        Cliente comPedido = criarClienteComConta();
        pedido(comPedido, "SEPARANDO");
        excluir(bearer(comPedido), comPedido, SENHA).andExpect(status().is(422))
                .andExpect(jsonPath("$.mensagem").value("há pedido ou reserva em andamento: conclua ou cancele antes de excluir o cadastro"));
    }

    @Test
    void rascunhoNaoImpedeEAAssinaturaPosteriorTemONomeDoTutor() throws Exception {
        Cliente cliente = criarClienteComConta();
        Usuario vet = criarUsuario(Perfil.VETERINARIO);
        long id = jdbc.queryForObject("""
                insert into atendimento (pet_id, veterinario_id, tipo, status, avaliacao, plano, proximos_passos, iniciado_em, atualizado_em)
                values (?, ?, 'CONSULTA', 'RASCUNHO', 'ok', 'ok', 'ok', now(), now()) returning id""", Long.class, pet(cliente, "Mel"), vet.getId());

        excluir(bearer(cliente), cliente, SENHA).andExpect(status().isNoContent());

        chamar(HttpMethod.POST, bearer(vet), "/atendimentos/" + id + "/assinar", "{\"versao\":0}").andExpect(status().isConflict());
        chamar(HttpMethod.POST, bearer(vet), "/atendimentos/" + id + "/assinar", "{\"versao\":1}").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select tutor_nome from atendimento where id = ?", String.class, id)).isEqualTo("Cliente Teste");

        // Documento com o nome de quem saiu: só a veterinária. E nada de novo entra para um pet arquivado.
        chamar(HttpMethod.GET, bearer(criarUsuario(Perfil.FUNCIONARIO)), "/atendimentos/" + id + "/declaracao", null).andExpect(status().isForbidden());
        chamar(HttpMethod.GET, bearer(vet), "/atendimentos/" + id + "/declaracao", null).andExpect(status().isOk());
        long petId = jdbc.queryForObject("select pet_id from atendimento where id = ?", Long.class, id);
        chamar(HttpMethod.POST, bearer(vet), "/pets/" + petId + "/termos", """
                {"tipo":"CIRURGIA","procedimento":"x","riscos":"x","status":"ASSINADO","responsavelNome":"Ana"}""").andExpect(status().is(422));
    }

    @Test
    void aPreviaMostraOCreditoQueSePerde() throws Exception {
        Cliente cliente = criarClienteComConta();
        jdbc.update("insert into credito_cliente (cliente_id, valor, motivo, criado_em) values (?, 80, 'teste', now())", cliente.getId());

        chamar(HttpMethod.GET, bearer(criarUsuario(Perfil.DONO)), "/clientes/" + cliente.getId() + "/anonimizacao", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.creditoPerdido").value(80));
        chamar(HttpMethod.GET, bearer(criarUsuario(Perfil.FUNCIONARIO)), "/clientes/" + cliente.getId() + "/anonimizacao", null)
                .andExpect(status().isForbidden());
    }

    @Test
    void salvarOCadastroDuranteAExclusaoNaoTrazOsDadosDeVolta() throws Exception {
        Cliente cliente = criarClienteComConta();
        String dono = bearer(criarUsuario(Perfil.DONO));
        CompletableFuture<Integer> edicao = new CompletableFuture<>();
        transacao.executeWithoutResult(t -> {
            clienteRepository.travar(cliente.getId()).orElseThrow().anonimizar(cliente.getUsuario().getId(), LocalDateTime.now());
            CompletableFuture.runAsync(() -> {
                try {
                    edicao.complete(chamar(HttpMethod.PUT, dono, "/clientes/" + cliente.getId(),
                            "{\"nome\":\"Volta\",\"telefone\":\"11912345678\",\"endereco\":%s}".formatted(enderecoJson()))
                            .andReturn().getResponse().getStatus());
                } catch (Exception e) {
                    edicao.completeExceptionally(e);
                }
            });
            assertThatThrownBy(() -> edicao.get(1, TimeUnit.SECONDS)).isInstanceOf(java.util.concurrent.TimeoutException.class);
        });

        assertThat(edicao.get(10, TimeUnit.SECONDS)).isEqualTo(404);
        assertThat(jdbc.queryForObject("select nome from cliente where id = ?", String.class, cliente.getId())).isEqualTo("Cadastro removido");
    }

    @Test
    void trocarASenhaNaoDesfazADesativacaoFeitaAoMesmoTempo() throws Exception {
        Usuario bruno = criarUsuario(Perfil.FUNCIONARIO);
        String token = bearer(bruno);
        CompletableFuture<Integer> troca = new CompletableFuture<>();
        transacao.executeWithoutResult(t -> {
            usuarioRepository.travar(bruno.getId()).orElseThrow().setAtivo(false);
            CompletableFuture.runAsync(() -> {
                try {
                    troca.complete(trocar(token, SENHA, "outra-senha-1").andReturn().getResponse().getStatus());
                } catch (Exception e) {
                    troca.completeExceptionally(e);
                }
            });
            assertThatThrownBy(() -> troca.get(1, TimeUnit.SECONDS)).isInstanceOf(java.util.concurrent.TimeoutException.class);
        });

        assertThat(troca.get(10, TimeUnit.SECONDS)).isEqualTo(403);
        assertThat(usuarioRepository.findById(bruno.getId()).orElseThrow().isAtivo()).isFalse();
    }

    @Test
    void exclusaoEsperaOPedidoQueEstaSendoGravadoEEntaoRecusa() throws Exception {
        Cliente cliente = criarClienteComConta();
        String token = bearer(cliente);
        CompletableFuture<Integer> exclusao = new CompletableFuture<>();
        transacao.executeWithoutResult(t -> {
            // Como o PedidoService: trava o cliente e só depois grava o pedido.
            clienteRepository.travarPorUsuario(cliente.getUsuario().getId()).orElseThrow();
            CompletableFuture.runAsync(() -> {
                try {
                    exclusao.complete(excluir(token, cliente, SENHA).andReturn().getResponse().getStatus());
                } catch (Exception e) {
                    exclusao.completeExceptionally(e);
                }
            });
            assertThatThrownBy(() -> exclusao.get(1, TimeUnit.SECONDS)).isInstanceOf(java.util.concurrent.TimeoutException.class);
            pedido(cliente, "RECEBIDO");
        });

        assertThat(exclusao.get(10, TimeUnit.SECONDS)).isEqualTo(422);
    }

    @Test
    void oBancoRecusaCadastroMeioAnonimizado() {
        Cliente cliente = criarClienteComConta();

        assertThatThrownBy(() -> jdbc.update("update cliente set cpf = null where id = ?", cliente.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update cliente set anonimizado_em = now(), anonimizado_por = ? where id = ?",
                cliente.getUsuario().getId(), cliente.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------------------------------------------------------------- senha

    @Test
    void trocarASenhaDerrubaOsTokensAntigosEOsNovosFuncionam() throws Exception {
        Usuario vet = criarUsuario(Perfil.VETERINARIO);
        String antigo = bearer(vet);

        String resposta = trocar(antigo, SENHA, "outra-senha-1").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String novo = "Bearer " + resposta.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        chamar(HttpMethod.GET, antigo, "/auth/eu", null).andExpect(status().isUnauthorized());
        chamar(HttpMethod.GET, novo, "/auth/eu", null).andExpect(status().isOk());
        chamar(HttpMethod.POST, "", "/auth/login", "{\"email\":\"" + vet.getEmail() + "\",\"senha\":\"outra-senha-1\"}").andExpect(status().isOk());
    }

    @Test
    void trocaDeSenhaValidaEBloqueiaForcaBruta() throws Exception {
        String token = bearer(criarUsuario(Perfil.FUNCIONARIO));

        trocar(token, SENHA, "curta").andExpect(status().isBadRequest());
        trocar(token, SENHA, SENHA).andExpect(status().is(422));
        for (int i = 0; i < 5; i++) {
            trocar(token, "errada", "outra-senha-1").andExpect(status().is(422));
        }
        trocar(token, SENHA, "outra-senha-1").andExpect(status().isTooManyRequests());
    }

    @Test
    void reativarAContaNaoRessuscitaOTokenAntigo() throws Exception {
        Usuario bruno = criarUsuario(Perfil.FUNCIONARIO);
        String token = bearer(bruno);
        String dono = bearer(criarUsuario(Perfil.DONO));
        chamar(HttpMethod.PATCH, dono, "/equipe/" + bruno.getId() + "/ativo", "{\"ativo\":false}").andExpect(status().isOk());
        chamar(HttpMethod.PATCH, dono, "/equipe/" + bruno.getId() + "/ativo", "{\"ativo\":true}").andExpect(status().isOk());

        chamar(HttpMethod.GET, token, "/auth/eu", null).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- cabeçalhos

    @Test
    void respostasNaoFicamEmCacheNemAbremEmIframe() throws Exception {
        chamar(HttpMethod.GET, bearer(criarUsuario(Perfil.DONO)), "/auth/eu", null)
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }
}
