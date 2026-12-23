package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.NotificacaoDTO;
import br.com.petvetfarma.api.service.NotificacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Qualquer pessoa logada vê os próprios avisos (o SecurityConfig já exige login). */
@RestController
@RequestMapping("/notificacoes")
@Tag(name = "Notificações", description = "Avisos dentro do app")
public class NotificacaoController {

    private final NotificacaoService service;

    public NotificacaoController(NotificacaoService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Últimos 30 avisos e quantos não foram lidos")
    public NotificacaoDTO minhas() {
        return service.minhas();
    }

    @PostMapping("/lidas")
    @Operation(summary = "Marca todos os avisos como lidos")
    public ResponseEntity<Void> marcarLidas() {
        service.marcarTodasComoLidas();
        return ResponseEntity.noContent().build();
    }
}
