package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Chamado pelo Spring Security quando uma rota protegida é acessada sem login.
 *
 * <p>Por que não basta o GlobalExceptionHandler: o bloqueio acontece num filtro, antes de a
 * requisição chegar ao controller, e o {@code @RestControllerAdvice} só vê exceções lançadas
 * dentro do controller. Sem esta classe, a resposta seria um 401 vazio, fora do padrão
 * {@link ErrorResponse}.</p>
 */
@Component
public class RespostaNaoAutenticado implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RespostaNaoAutenticado(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ErrorResponse corpo = new ErrorResponse(LocalDateTime.now(), HttpStatus.UNAUTHORIZED.value(),
                "autenticação necessária", request.getRequestURI());
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), corpo);
    }
}
