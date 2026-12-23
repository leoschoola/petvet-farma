package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.AreaEntregaDTO;
import br.com.petvetfarma.api.dto.AreaEntregaRequestDTO;
import br.com.petvetfarma.api.dto.EntregaCepDTO;
import br.com.petvetfarma.api.service.AreaEntregaService;
import br.com.petvetfarma.api.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** A consulta por CEP é pública (qualquer visitante pergunta se a loja entrega); a lista de áreas é do dono. */
@RestController
@RequestMapping("/entrega")
@Tag(name = "Entrega", description = "Área de entrega (até 3 km) e frete")
public class EntregaController {

    private final PedidoService pedidoService;
    private final AreaEntregaService areaEntregaService;

    public EntregaController(PedidoService pedidoService, AreaEntregaService areaEntregaService) {
        this.pedidoService = pedidoService;
        this.areaEntregaService = areaEntregaService;
    }

    @GetMapping("/cep/{cep}")
    @Operation(summary = "A loja entrega neste CEP? Se sim, qual o frete")
    public EntregaCepDTO consultar(@PathVariable String cep) {
        return pedidoService.consultarCep(cep);
    }

    @GetMapping("/area")
    @PreAuthorize("hasRole('DONO')")
    @Operation(summary = "Começos de CEP atendidos")
    public List<AreaEntregaDTO> listarAreas() {
        return areaEntregaService.listar();
    }

    @PutMapping("/area/{prefixo}")
    @PreAuthorize("hasRole('DONO')")
    @Operation(summary = "Inclui ou renomeia uma área")
    public AreaEntregaDTO salvarArea(@PathVariable String prefixo, @Valid @RequestBody AreaEntregaRequestDTO dto) {
        return areaEntregaService.salvar(prefixo, dto.regiao());
    }

    @DeleteMapping("/area/{prefixo}")
    @PreAuthorize("hasRole('DONO')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Para de entregar numa área")
    public void apagarArea(@PathVariable String prefixo) {
        areaEntregaService.apagar(prefixo);
    }
}
