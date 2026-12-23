package br.com.petvetfarma.api.exception;

import br.com.petvetfarma.api.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * Converte exceções em respostas HTTP com {@link ErrorResponse}.
 *
 * <p>Por que existe: o service só lança exceções que descrevem o problema no vocabulário do negócio
 * ({@link RegraNegocioException}, {@link ConflitoException}...). Ele não sabe nada de HTTP.
 * Este handler é o único lugar que decide "isso vira 422", "isso vira 409". Assim as regras
 * ficam testáveis sem servidor e o formato de erro é sempre o mesmo.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> tratarErroDeValidacao(MethodArgumentNotValidException exception,
                                                               HttpServletRequest request) {
        String mensagem = exception.getBindingResult().getFieldErrors().stream()
                .map(erro -> erro.getField() + ": " + erro.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return responder(HttpStatus.BAD_REQUEST, mensagem, request);
    }

    /**
     * Validação de parâmetros que não são um objeto só (ex.: uma lista de DTOs no corpo).
     * O Spring valida cada elemento e junta os erros aqui.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> tratarValidacaoDeMetodo(HandlerMethodValidationException exception,
                                                                 HttpServletRequest request) {
        String mensagem = exception.getAllErrors().stream()
                .map(erro -> erro instanceof FieldError campo
                        ? campo.getField() + ": " + campo.getDefaultMessage()
                        : erro.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return responder(HttpStatus.BAD_REQUEST, mensagem, request);
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<ErrorResponse> tratarRecursoNaoEncontrado(RecursoNaoEncontradoException exception,
                                                                    HttpServletRequest request) {
        logarExcecaoDeNegocio(exception, request);
        return responder(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler(ConflitoException.class)
    public ResponseEntity<ErrorResponse> tratarConflito(ConflitoException exception, HttpServletRequest request) {
        logarExcecaoDeNegocio(exception, request);
        return responder(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<ErrorResponse> tratarRegraNegocio(RegraNegocioException exception,
                                                            HttpServletRequest request) {
        logarExcecaoDeNegocio(exception, request);
        return responder(HttpStatus.UNPROCESSABLE_CONTENT, exception.getMessage(), request);
    }

    @ExceptionHandler(AcessoNegadoException.class)
    public ResponseEntity<ErrorResponse> tratarAcessoNegadoPorPosse(AcessoNegadoException exception,
                                                                    HttpServletRequest request) {
        logarExcecaoDeNegocio(exception, request);
        return responder(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<ErrorResponse> tratarCredenciaisInvalidas(CredenciaisInvalidasException exception,
                                                                    HttpServletRequest request) {
        // O log não leva o email tentado (dado pessoal).
        logarExcecaoDeNegocio(exception, request);
        return responder(HttpStatus.UNAUTHORIZED, exception.getMessage(), request);
    }

    @ExceptionHandler(MuitasTentativasException.class)
    public ResponseEntity<ErrorResponse> tratarMuitasTentativas(MuitasTentativasException exception,
                                                                HttpServletRequest request) {
        logarExcecaoDeNegocio(exception, request);
        ResponseEntity<ErrorResponse> resposta = responder(HttpStatus.TOO_MANY_REQUESTS, exception.getMessage(), request);
        return ResponseEntity.status(resposta.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.getSegundosRestantes()))
                .body(resposta.getBody());
    }

    // Violação de restrição do banco (ex.: dois cadastros simultâneos com o mesmo CPF).
    // Sem detalhes na resposta: a mensagem do banco pode expor nomes de tabelas e colunas.
    /**
     * Trava otimista: duas pessoas salvaram a mesma linha ao mesmo tempo (UPDATE ... WHERE versao = ? não achou
     * a linha). Quem chegou depois recebe 409 e recarrega, em vez de apagar o que o outro escreveu.
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> tratarTravaOtimista(ObjectOptimisticLockingFailureException exception,
                                                             HttpServletRequest request) {
        return responder(HttpStatus.CONFLICT, "o registro mudou em outra tela: recarregue para não perder nada", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> tratarViolacaoDeIntegridade(DataIntegrityViolationException exception,
                                                                     HttpServletRequest request) {
        log.warn("Violação de integridade em {} {}", request.getMethod(), request.getRequestURI());
        return responder(HttpStatus.CONFLICT, "a operação conflita com dados já existentes", request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> tratarCorpoInvalido(HttpMessageNotReadableException exception,
                                                             HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "corpo da requisição inválido ou mal formatado", request);
    }

    // Upload maior que spring.servlet.multipart.max-file-size: o Spring recusa antes do controller.
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> tratarUploadGrande(MaxUploadSizeExceededException exception,
                                                            HttpServletRequest request) {
        return responder(HttpStatus.CONTENT_TOO_LARGE, "arquivo grande demais", request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> tratarParteAusente(MissingServletRequestPartException exception,
                                                            HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "arquivo obrigatório ausente: " + exception.getRequestPartName(), request);
    }

    // Sem este handler, o Spring responderia em inglês ("Required parameter ... is not present").
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> tratarParametroAusente(MissingServletRequestParameterException exception,
                                                                HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "parâmetro obrigatório ausente: " + exception.getParameterName(), request);
    }

    @ExceptionHandler(TypeMismatchException.class)
    public ResponseEntity<ErrorResponse> tratarTipoInvalido(TypeMismatchException exception,
                                                            HttpServletRequest request) {
        return responder(HttpStatus.BAD_REQUEST, "valor inválido para o parâmetro " + exception.getPropertyName(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> tratarNaoAutenticado(AuthenticationException exception,
                                                              HttpServletRequest request) {
        return responder(HttpStatus.UNAUTHORIZED, "autenticação necessária", request);
    }

    // Lançada pelo @PreAuthorize. Sem este handler, cairia no fallback e viraria 500.
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> tratarAcessoNegado(AccessDeniedException exception,
                                                            HttpServletRequest request) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null || autenticacao instanceof AnonymousAuthenticationToken) {
            return responder(HttpStatus.UNAUTHORIZED, "autenticação necessária", request);
        }
        log.warn("Acesso negado em {} {}", request.getMethod(), request.getRequestURI());
        return responder(HttpStatus.FORBIDDEN, "acesso negado", request);
    }

    // Fallback: o Spring escolhe sempre o handler mais específico, então este só
    // é usado quando nenhum dos anteriores corresponde à exceção.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> tratarErroInesperado(Exception exception, HttpServletRequest request) {
        // Exceções do próprio Spring MVC (rota inexistente, método não suportado etc.)
        // já carregam o status correto: mantém esse status.
        if (exception instanceof org.springframework.web.ErrorResponse errorResponse) {
            String detalhe = errorResponse.getBody().getDetail();
            return responder(errorResponse.getStatusCode(), detalhe != null ? detalhe : "requisição inválida", request);
        }
        // Só método e URI (sem query string, que pode carregar dados pessoais).
        log.error("Erro inesperado em {} {}", request.getMethod(), request.getRequestURI(), exception);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "erro interno no servidor", request);
    }

    // Exceções de negócio são esperadas: WARN sem stack trace. As mensagens contêm
    // apenas ids e regras, nunca dados pessoais (LGPD).
    private void logarExcecaoDeNegocio(RuntimeException exception, HttpServletRequest request) {
        // Sem a mensagem: ela pode citar o remédio receitado, e com o id da URL viraria dado clínico no log.
        log.warn("{} em {} {}", exception.getClass().getSimpleName(), request.getMethod(), request.getRequestURI());
    }

    private ResponseEntity<ErrorResponse> responder(HttpStatusCode status, String mensagem, HttpServletRequest request) {
        ErrorResponse corpo = new ErrorResponse(LocalDateTime.now(), status.value(), mensagem, request.getRequestURI());
        return ResponseEntity.status(status).body(corpo);
    }
}
