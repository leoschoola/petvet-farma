package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.TaxaCartaoDTO;
import br.com.petvetfarma.api.service.TaxaCartaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Taxas da maquininha: dado só do dono. */
@RestController
@RequestMapping("/taxas-cartao")
@PreAuthorize("hasRole('DONO')")
@Tag(name = "Taxas de cartão", description = "Percentual cobrado pela maquininha por forma e parcelas")
public class TaxaCartaoController {

    private final TaxaCartaoService service;

    public TaxaCartaoController(TaxaCartaoService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista as taxas (débito e crédito de 1 a 12x)")
    public List<TaxaCartaoDTO> listar() {
        return service.listar();
    }

    @PutMapping
    @Operation(summary = "Altera as taxas enviadas")
    public List<TaxaCartaoDTO> atualizar(@RequestBody @NotEmpty(message = "envie pelo menos uma taxa")
                                         List<@Valid TaxaCartaoDTO> taxas) {
        return service.atualizar(taxas);
    }
}
