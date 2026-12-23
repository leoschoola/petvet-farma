package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.CpfFixture;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.RacaRepository;
import br.com.petvetfarma.api.model.Especie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClientePetIntegracaoTest extends IntegracaoBase {

    @Autowired private RacaRepository racaRepository;

    private long racaId(Especie especie, String nome) {
        return racaRepository.findByEspecieOrderByNomeAsc(especie).stream()
                .filter(r -> r.getNome().equals(nome)).findFirst().orElseThrow().getId();
    }

    private String petJson(String nome, long racaId, String nascimento) {
        return """
                {"nome":"%s","racaId":%d,"sexo":"MACHO","dataNascimento":"%s","castrado":false}"""
                .formatted(nome, racaId, nascimento);
    }

    private long cadastrarPet(Cliente cliente, String nome, long racaId) throws Exception {
        String resposta = mockMvc.perform(post("/clientes/" + cliente.getId() + "/pets")
                        .header("Authorization", bearer(cliente))
                        .contentType(MediaType.APPLICATION_JSON).content(petJson(nome, racaId, "2022-05-01")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(resposta.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }

    @Test
    void clienteCadastraPetEAEspecieVemDaRaca() throws Exception {
        Cliente ana = criarClienteComConta();
        long siames = racaId(Especie.GATO, "Siamês");

        mockMvc.perform(post("/clientes/" + ana.getId() + "/pets").header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON).content(petJson("Mia", siames, "2024-01-15")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.especie").value("GATO"))
                .andExpect(jsonPath("$.raca.nome").value("Siamês"));

        mockMvc.perform(get("/clientes/" + ana.getId() + "/pets").header("Authorization", bearer(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Mia"));
    }

    @Test
    void clienteNaoVeDadosNemPetsDeOutroCliente() throws Exception {
        Cliente ana = criarClienteComConta();
        Cliente intruso = criarClienteComConta();
        long petDaAna = cadastrarPet(ana, "Thor", racaId(Especie.CAO, "Beagle"));

        mockMvc.perform(get("/clientes/" + ana.getId()).header("Authorization", bearer(intruso)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("você só pode acessar os seus próprios dados"));
        mockMvc.perform(get("/clientes/" + ana.getId() + "/pets").header("Authorization", bearer(intruso)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/pets/" + petDaAna).header("Authorization", bearer(intruso)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/pets/" + petDaAna).header("Authorization", bearer(intruso)))
                .andExpect(status().isForbidden());
    }

    @Test
    void equipeVeQualquerClienteEClienteNaoUsaABuscaDoBalcao() throws Exception {
        Cliente ana = criarClienteComConta();
        Usuario vet = criarUsuario(Perfil.VETERINARIO);

        mockMvc.perform(get("/clientes/" + ana.getId()).header("Authorization", bearer(vet)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temConta").value(true));
        mockMvc.perform(get("/clientes").param("busca", ana.getCpf().substring(0, 5))
                        .header("Authorization", bearer(ana)))
                .andExpect(status().isForbidden());
    }

    @Test
    void balcaoCadastraClienteSemContaEAchaPeloComecoDoCpf() throws Exception {
        Usuario bruno = criarUsuario(Perfil.FUNCIONARIO);
        String cpf = CpfFixture.novo();
        String corpo = """
                {"nome":"Carlos Balcão","cpf":"%s","telefone":"11 3333-4444","endereco":%s}"""
                .formatted(cpf, enderecoJson());

        mockMvc.perform(post("/clientes").header("Authorization", bearer(bruno))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cpf").value(cpf))
                .andExpect(jsonPath("$.telefone").value("1133334444"))
                .andExpect(jsonPath("$.endereco.uf").value("SP"))
                .andExpect(jsonPath("$.temConta").value(false));

        mockMvc.perform(get("/clientes").param("busca", cpf.substring(0, 9)).header("Authorization", bearer(bruno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].cpf", hasItem(cpf)));

        // Mesmo CPF de novo: 409.
        mockMvc.perform(post("/clientes").header("Authorization", bearer(bruno))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("cpf já cadastrado"));
    }

    @Test
    void petDesativadoSaiDaListaETrocarCaoPorGatoDa422() throws Exception {
        Cliente ana = criarClienteComConta();
        long petId = cadastrarPet(ana, "Rex", racaId(Especie.CAO, "Poodle"));

        mockMvc.perform(put("/pets/" + petId).header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(petJson("Rex", racaId(Especie.GATO, "Persa"), "2022-05-01")))
                .andExpect(status().isUnprocessableContent());

        mockMvc.perform(delete("/pets/" + petId).header("Authorization", bearer(ana)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/clientes/" + ana.getId() + "/pets").header("Authorization", bearer(ana)))
                .andExpect(jsonPath("$[*].nome", not(hasItem("Rex"))));
    }

    @Test
    void nascimentoNoFuturoResponde400() throws Exception {
        Cliente ana = criarClienteComConta();

        mockMvc.perform(post("/clientes/" + ana.getId() + "/pets").header("Authorization", bearer(ana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(petJson("Futuro", racaId(Especie.CAO, "Pug"), "2999-01-01")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("dataNascimento: a data de nascimento não pode ser no futuro"));
    }

    @Test
    void racasSaoPublicasEFiltradasPorEspecie() throws Exception {
        mockMvc.perform(get("/racas").param("especie", "GATO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].especie", not(hasItem("CAO"))))
                .andExpect(jsonPath("$[*].nome", hasItem("SRD (sem raça definida)")));
        mockMvc.perform(get("/racas").param("especie", "PEIXE"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/racas"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("parâmetro obrigatório ausente: especie"));
    }
}
