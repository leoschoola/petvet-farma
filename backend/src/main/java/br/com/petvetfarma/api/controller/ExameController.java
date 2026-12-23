package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.ConferirExameRequestDTO;
import br.com.petvetfarma.api.dto.ExameDonoDTO;
import br.com.petvetfarma.api.dto.ExameTipoDTO;
import br.com.petvetfarma.api.dto.MargemExamesDTO;
import br.com.petvetfarma.api.dto.ParceiroDTO;
import br.com.petvetfarma.api.dto.ParceiroRequestDTO;
import br.com.petvetfarma.api.model.StatusExame;
import br.com.petvetfarma.api.service.ExameService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Exames terceirizados: a veterinária escolhe exame e parceiro; o dono confere o custo e vê a margem. */
@RestController
@Tag(name = "Exames", description = "Parceiros, conferência de custo e margem dos exames terceirizados")
public class ExameController {

    private static final String DONO = "hasRole('DONO')";
    private static final String DONO_OU_VET = "hasAnyRole('DONO','VETERINARIO')";

    private final ExameService exameService;

    public ExameController(ExameService exameService) {
        this.exameService = exameService;
    }

    @GetMapping("/exames/tipos")
    @PreAuthorize(DONO_OU_VET)
    @Operation(summary = "Exames que a clínica encaminha, com o preço cobrado do tutor")
    public List<ExameTipoDTO> tipos() {
        return exameService.tipos();
    }

    @GetMapping("/parceiros")
    @PreAuthorize(DONO_OU_VET)
    @Operation(summary = "Parceiros ativos")
    public List<ParceiroDTO> parceiros() {
        return exameService.parceiros();
    }

    @PostMapping("/parceiros")
    @PreAuthorize(DONO)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um parceiro")
    public ParceiroDTO cadastrarParceiro(@Valid @RequestBody ParceiroRequestDTO dto) {
        return exameService.cadastrarParceiro(dto);
    }

    @GetMapping("/exames")
    @PreAuthorize(DONO)
    @Operation(summary = "Pedidos de exame por status (sem conteúdo clínico)")
    public List<ExameDonoDTO> listar(@RequestParam(defaultValue = "A_CONFERIR") StatusExame status) {
        return exameService.listar(status);
    }

    @PostMapping("/exames/{id}/conferir")
    @PreAuthorize(DONO)
    @Operation(summary = "Confirma o parceiro e o custo; a partir daí o exame entra na margem")
    public ExameDonoDTO conferir(@PathVariable Long id, @Valid @RequestBody ConferirExameRequestDTO dto) {
        return exameService.conferir(id, dto);
    }

    @GetMapping("/exames/margem")
    @PreAuthorize(DONO)
    @Operation(summary = "Margem dos exames conferidos no período")
    public MargemExamesDTO margem(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return exameService.margem(de, ate);
    }
}
