package br.com.petvetfarma.api.integracao;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LojaIntegracaoTest extends IntegracaoBase {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void lojaEPublicaEVemDaMigracaoV1() throws Exception {
        mockMvc.perform(get("/loja"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("PetVet Farma"))
                .andExpect(jsonPath("$.endereco.logradouro").value("Rua José Barros Magaldi"))
                .andExpect(jsonPath("$.endereco.cep").value("05815000"))
                .andExpect(jsonPath("$.links.whatsapp").value("https://wa.me/551158510836"))
                .andExpect(jsonPath("$.links.instagram").value("https://www.instagram.com/petvetfarma/"));
    }

    @Test
    void rotaProtegidaSemLoginResponde401NoFormatoPadrao() throws Exception {
        mockMvc.perform(post("/loja"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensagem").value("autenticação necessária"))
                .andExpect(jsonPath("$.caminho").value("/loja"));
    }

    @Test
    void healthCheckEstaNoAr() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
