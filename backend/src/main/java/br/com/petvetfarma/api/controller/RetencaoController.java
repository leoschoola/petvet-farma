package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.ClienteSumidoDTO;
import br.com.petvetfarma.api.dto.MensagemDTO;
import br.com.petvetfarma.api.model.StatusMensagem;
import br.com.petvetfarma.api.service.MensagemService;
import br.com.petvetfarma.api.service.RetencaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/retencao")
@PreAuthorize("hasRole('DONO')")
@Tag(name = "Retenção", description = "Clientes sumidos e fila de WhatsApp (só o dono)")
public class RetencaoController {

    private final RetencaoService retencaoService;
    private final MensagemService mensagemService;

    public RetencaoController(RetencaoService retencaoService, MensagemService mensagemService) {
        this.retencaoService = retencaoService;
        this.mensagemService = mensagemService;
    }

    @GetMapping("/sumidos")
    @Operation(summary = "Clientes sem visita há 30, 60 ou 90 dias")
    public List<ClienteSumidoDTO> sumidos(@RequestParam(defaultValue = "30") int dias) {
        return retencaoService.sumidos(dias);
    }

    @PostMapping("/sumidos/{clienteId}/mensagem")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Põe o convite do cliente na fila (uma vez por ausência e faixa)")
    public MensagemDTO convidar(@PathVariable Long clienteId) {
        return retencaoService.convidar(clienteId);
    }

    @GetMapping("/mensagens")
    @Operation(summary = "Últimas 50 mensagens, com o resultado do envio")
    public List<MensagemDTO> mensagens(@RequestParam(required = false) StatusMensagem status) {
        return mensagemService.listar(status);
    }

    @PostMapping("/mensagens/{id}/reenviar")
    @Operation(summary = "Devolve à fila uma mensagem que falhou")
    public MensagemDTO reenviar(@PathVariable Long id) {
        return mensagemService.reenviar(id);
    }
}
