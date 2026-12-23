package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.CpfFixture;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegracaoTest extends IntegracaoBase {

    private String loginJson(String email, String senha) {
        return "{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}";
    }

    @Test
    void cadastroDevolveTokenQueFuncionaNoEu() throws Exception {
        String email = "novo-" + UUID.randomUUID() + "@teste.dev";
        String corpo = """
                {"nome":"Joana","email":"%s","senha":"12345678","cpf":"%s","telefone":"(11) 91234-5678",
                 "endereco":%s,"consentimentoWhatsapp":true}""".formatted(email, CpfFixture.novo(), enderecoJson());

        String resposta = mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario.perfil").value("CLIENTE"))
                .andExpect(jsonPath("$.usuario.clienteId").isNumber())
                .andReturn().getResponse().getContentAsString();
        String token = resposta.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/auth/eu").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.nome").value("Joana"));
    }

    @Test
    void senhaComAcentoAlemDe72BytesResponde400SemErro500() throws Exception {
        // 40 "ç" = 40 caracteres, mas 80 bytes: passa num @Size(max = 72) e quebraria o BCrypt.
        String senha = "ç".repeat(40);
        mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Joana","email":"bytes-%s@teste.dev","senha":"%s","cpf":"%s","telefone":"11912345678",
                 "endereco":%s}
                """.formatted(System.nanoTime(), senha, CpfFixture.novo(), enderecoJson())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("letras com acento contam 2")));

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("ninguem@teste.dev", senha)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cadastroComCpfInvalidoResponde400() throws Exception {
        String corpo = """
                {"nome":"Joana","email":"x-%s@teste.dev","senha":"12345678","cpf":"123.456.789-00",
                 "telefone":"11912345678","endereco":%s}""".formatted(UUID.randomUUID(), enderecoJson());

        mockMvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("cpf: cpf inválido"));
    }

    @Test
    void loginCertoDevolveTokenEPerfil() throws Exception {
        Usuario bruno = criarUsuario(Perfil.FUNCIONARIO);

        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(bruno.getEmail().toUpperCase(), SENHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.usuario.perfil").value("FUNCIONARIO"))
                .andExpect(jsonPath("$.usuario.senhaHash").doesNotExist());
    }

    @Test
    void cincoSenhasErradasBloqueiamOLoginCom429() throws Exception {
        Usuario alvo = criarUsuario(Perfil.CLIENTE);
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(loginJson(alvo.getEmail(), "errada")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensagem").value("email ou senha inválidos"));
        }

        // Nem a senha certa entra enquanto o bloqueio durar.
        mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(alvo.getEmail(), SENHA)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void tokenInvalidoEmRotaProtegidaResponde401() throws Exception {
        mockMvc.perform(get("/auth/eu").header("Authorization", "Bearer nao-e-um-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("autenticação necessária"));
    }
}
