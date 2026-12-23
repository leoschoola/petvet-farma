package br.com.petvetfarma.api.integracao;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Confere que erros do próprio Spring também saem no formato ErrorResponse. */
class ErrosIntegracaoTest extends IntegracaoBase {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser
    void rotaInexistenteResponde404NoFormatoPadrao() throws Exception {
        mockMvc.perform(get("/nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.caminho").value("/nao-existe"))
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    @WithMockUser
    void metodoNaoSuportadoResponde405NoFormatoPadrao() throws Exception {
        mockMvc.perform(post("/loja"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }
}
