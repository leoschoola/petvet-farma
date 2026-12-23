package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.TermoDTO;
import br.com.petvetfarma.api.dto.TermoRequestDTO;
import br.com.petvetfarma.api.model.TipoTermo;
import br.com.petvetfarma.api.service.TermoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@PreAuthorize("hasRole('VETERINARIO')")
@Tag(name = "Termos", description = "Termos de consentimento (cirurgia, anestesia, eutanásia)")
public class TermoController {

    private final TermoService termoService;

    public TermoController(TermoService termoService) {
        this.termoService = termoService;
    }

    @PostMapping("/pets/{id}/termos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra o termo assinado ou a recusa (com duas testemunhas)")
    public TermoDTO registrar(@PathVariable Long id, @Valid @RequestBody TermoRequestDTO dto) {
        return termoService.registrar(id, dto);
    }

    @GetMapping("/termos")
    @Operation(summary = "Lista termos por pet, tutor ou CPF")
    public List<TermoDTO> buscar(@RequestParam(defaultValue = "") String busca) {
        return termoService.buscar(busca);
    }

    @GetMapping("/termos/{id}/pdf")
    @Operation(summary = "Termo registrado em PDF")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return Pdfs.resposta(termoService.pdf(id), "termo-" + id + ".pdf");
    }

    @GetMapping("/termos/modelo")
    @Operation(summary = "Termo em branco para imprimir e assinar")
    public ResponseEntity<byte[]> modelo(@RequestParam Long petId, @RequestParam TipoTermo tipo,
                                         @RequestParam(required = false) String procedimento) {
        if (procedimento != null && procedimento.length() > 200) {
            procedimento = procedimento.substring(0, 200);
        }
        return Pdfs.resposta(termoService.modelo(petId, tipo, procedimento), "termo-em-branco.pdf");
    }
}
