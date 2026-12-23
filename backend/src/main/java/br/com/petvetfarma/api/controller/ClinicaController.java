package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AdendoRequestDTO;
import br.com.petvetfarma.api.dto.AssinarRequestDTO;
import br.com.petvetfarma.api.dto.AtendimentoDTO;
import br.com.petvetfarma.api.dto.AtendimentoRequestDTO;
import br.com.petvetfarma.api.dto.AtendimentoResumoDTO;
import br.com.petvetfarma.api.dto.FichaClinicaDTO;
import br.com.petvetfarma.api.dto.FichaClinicaRequestDTO;
import br.com.petvetfarma.api.dto.FichaPetDTO;
import br.com.petvetfarma.api.dto.NovoAtendimentoRequestDTO;
import br.com.petvetfarma.api.dto.PetClinicaDTO;
import br.com.petvetfarma.api.service.ClinicaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Prontuário. Gap P7 em duas camadas: o {@code @PreAuthorize} deixa o balcão e o dono fora do conteúdo clínico;
 * o service confere se o tutor é dono do pet e esconde dele o que ainda é rascunho.
 */
@RestController
@Tag(name = "Clínica", description = "Ficha do pet, atendimentos SOAP, assinatura, adendos e documentos")
public class ClinicaController {

    static final String VET = "hasRole('VETERINARIO')";
    static final String VET_OU_TUTOR = "hasAnyRole('VETERINARIO','CLIENTE')";

    private final ClinicaService clinicaService;

    public ClinicaController(ClinicaService clinicaService) {
        this.clinicaService = clinicaService;
    }

    @GetMapping("/clinica/pets")
    @PreAuthorize(VET)
    @Operation(summary = "Busca pacientes por nome do pet, do tutor ou CPF")
    public List<PetClinicaDTO> buscarPets(@RequestParam(defaultValue = "") String busca) {
        return clinicaService.buscarPets(busca);
    }

    @GetMapping("/pets/{id}/ficha")
    @PreAuthorize(VET)
    @Operation(summary = "Ficha clínica: alertas no topo, atendimentos, vacinas e termos")
    public FichaPetDTO ficha(@PathVariable Long id) {
        return clinicaService.ficha(id);
    }

    @PutMapping("/pets/{id}/ficha-clinica")
    @PreAuthorize(VET)
    @Operation(summary = "Atualiza alergias, problemas ativos, uso contínuo e pendências")
    public FichaClinicaDTO atualizarFicha(@PathVariable Long id, @Valid @RequestBody FichaClinicaRequestDTO dto) {
        return clinicaService.atualizarFicha(id, dto);
    }

    @GetMapping("/pets/{id}/prontuario")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Atendimentos assinados do pet, para o tutor")
    public List<AtendimentoResumoDTO> prontuarioDoTutor(@PathVariable Long id) {
        return clinicaService.prontuarioDoTutor(id);
    }

    @PostMapping("/pets/{id}/atendimentos")
    @PreAuthorize(VET)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Abre um atendimento (rascunho)")
    public AtendimentoDTO abrir(@PathVariable Long id, @Valid @RequestBody NovoAtendimentoRequestDTO dto) {
        return clinicaService.abrir(id, dto);
    }

    @GetMapping("/atendimentos/rascunhos")
    @PreAuthorize(VET)
    @Operation(summary = "Meus atendimentos ainda não assinados")
    public List<AtendimentoResumoDTO> rascunhos() {
        return clinicaService.meusRascunhos();
    }

    @GetMapping("/atendimentos/{id}")
    @PreAuthorize(VET_OU_TUTOR)
    @Operation(summary = "Atendimento completo (o tutor só vê assinado)")
    public AtendimentoDTO buscar(@PathVariable Long id) {
        return clinicaService.buscar(id);
    }

    @PutMapping("/atendimentos/{id}")
    @PreAuthorize(VET)
    @Operation(summary = "Salva o rascunho (409 se outra tela salvou antes)")
    public AtendimentoDTO salvar(@PathVariable Long id, @Valid @RequestBody AtendimentoRequestDTO dto) {
        return clinicaService.salvar(id, dto);
    }

    @PostMapping("/atendimentos/{id}/assinar")
    @PreAuthorize(VET)
    @Operation(summary = "Assina com login + CRMV; depois disso só adendo")
    public AtendimentoDTO assinar(@PathVariable Long id, @Valid @RequestBody AssinarRequestDTO dto) {
        return clinicaService.assinar(id, dto.versao());
    }

    @PostMapping("/atendimentos/{id}/adendos")
    @PreAuthorize(VET)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adendo a um atendimento assinado")
    public AtendimentoDTO adendo(@PathVariable Long id, @Valid @RequestBody AdendoRequestDTO dto) {
        return clinicaService.adicionarAdendo(id, dto);
    }

    @GetMapping("/atendimentos/{id}/pdf")
    @PreAuthorize(VET_OU_TUTOR)
    @Operation(summary = "Cópia do prontuário em PDF")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return Pdfs.resposta(clinicaService.pdfDoAtendimento(id), "prontuario-" + id + ".pdf");
    }

    @GetMapping("/atendimentos/{id}/declaracao")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Declaração de comparecimento em PDF (equipe ou o tutor)")
    public ResponseEntity<byte[]> declaracao(@PathVariable Long id) {
        return Pdfs.resposta(clinicaService.declaracaoDeComparecimento(id), "declaracao-" + id + ".pdf");
    }
}
