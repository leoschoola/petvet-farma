package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EquipeIntegracaoTest extends IntegracaoBase {

    @Test
    void donoCadastraVeterinariaComCrmv() throws Exception {
        Usuario dono = criarUsuario(Perfil.DONO);
        String corpo = """
                {"nome":"Dra. Lia","email":"lia-%s@teste.dev","senha":"12345678","perfil":"VETERINARIO","crmv":"CRMV-SP 123"}"""
                .formatted(UUID.randomUUID());

        mockMvc.perform(post("/equipe").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("VETERINARIO"))
                .andExpect(jsonPath("$.crmv").value("CRMV-SP 123"));
    }

    @Test
    void veterinariaSemCrmvResponde422() throws Exception {
        Usuario dono = criarUsuario(Perfil.DONO);
        String corpo = """
                {"nome":"Dra. Lia","email":"lia-%s@teste.dev","senha":"12345678","perfil":"VETERINARIO"}"""
                .formatted(UUID.randomUUID());

        mockMvc.perform(post("/equipe").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value("crmv é obrigatório para veterinário"));
    }

    @Test
    void funcionarioNaoMexeNaEquipe() throws Exception {
        mockMvc.perform(get("/equipe").header("Authorization", bearer(criarUsuario(Perfil.FUNCIONARIO))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("acesso negado"));
    }

    @Test
    void funcionarioDesativadoPerdeOAcessoNaHora() throws Exception {
        Usuario dono = criarUsuario(Perfil.DONO);
        Usuario bruno = criarUsuario(Perfil.FUNCIONARIO);
        String tokenDoBruno = bearer(bruno);

        mockMvc.perform(get("/auth/eu").header("Authorization", tokenDoBruno)).andExpect(status().isOk());

        mockMvc.perform(patch("/equipe/" + bruno.getId() + "/ativo").header("Authorization", bearer(dono))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        // O mesmo token, ainda dentro da validade, já não vale.
        mockMvc.perform(get("/auth/eu").header("Authorization", tokenDoBruno)).andExpect(status().isUnauthorized());
    }
}
