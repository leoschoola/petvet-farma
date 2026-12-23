package br.com.petvetfarma.api.controller;

import br.com.petvetfarma.api.dto.CadastroClienteRequestDTO;
import br.com.petvetfarma.api.dto.LoginRequestDTO;
import br.com.petvetfarma.api.dto.LoginResponseDTO;
import br.com.petvetfarma.api.dto.TrocarSenhaRequestDTO;
import br.com.petvetfarma.api.dto.UsuarioResponseDTO;
import br.com.petvetfarma.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login, cadastro de cliente e usuário logado")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Entra com email e senha e recebe o token JWT")
    public LoginResponseDTO login(@Valid @RequestBody LoginRequestDTO dto, HttpServletRequest request) {
        // Em produção, getRemoteAddr já é o IP real do cliente, vindo do proxy confiável
        // (server.forward-headers-strategy=native em application-prod.properties).
        return authService.login(dto, request.getRemoteAddr());
    }

    @PostMapping("/cadastro")
    @Operation(summary = "Cadastro de cliente pelo app (já devolve o token)")
    public ResponseEntity<LoginResponseDTO> cadastrar(@Valid @RequestBody CadastroClienteRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.cadastrarCliente(dto));
    }

    @PutMapping("/senha")
    @Operation(summary = "Troca a própria senha. Os outros aparelhos saem da conta; este recebe um token novo")
    public LoginResponseDTO trocarSenha(@Valid @RequestBody TrocarSenhaRequestDTO dto, HttpServletRequest request) {
        return authService.trocarSenha(dto, request.getRemoteAddr());
    }

    @GetMapping("/eu")
    @Operation(summary = "Quem está logado")
    public UsuarioResponseDTO eu() {
        return authService.eu();
    }
}
