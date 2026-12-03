package br.ufg.inf.spd.api.web;

import br.ufg.inf.spd.api.servico.RecursoNaoEncontradoException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converte exceções em respostas de erro no formato Problem Details (RFC 9457,
 * {@code application/problem+json}).
 *
 * <p>Estende {@link ResponseEntityExceptionHandler}, que já trata os erros do próprio Spring
 * MVC (JSON mal formado, método não suportado etc.). Aqui entram os erros da aplicação:</p>
 * <ul>
 *   <li>{@link RecursoNaoEncontradoException}: 404;</li>
 *   <li>{@link OptimisticLockingFailureException}: 409, versão desatualizada;</li>
 *   <li>{@link DuplicateKeyException}: 409, id ou campo único repetido;</li>
 *   <li>falha de Bean Validation: 400, com o campo {@code erros} listando cada campo inválido.</li>
 * </ul>
 */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

    /** Construtor usado pelo Spring. */
    public TratadorDeErros() {
    }

    /**
     * Documento inexistente.
     *
     * @param e exceção lançada pelo serviço
     * @return problema com status 404
     */
    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(RecursoNaoEncontradoException e) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        problema.setTitle("Recurso não encontrado");
        problema.setProperty("recurso", e.getRecurso());
        problema.setProperty("id", e.getId());
        return problema;
    }

    /**
     * Gravação com versão desatualizada.
     *
     * @param e exceção lançada pelo Spring Data
     * @return problema com status 409
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail conflitoDeVersao(OptimisticLockingFailureException e) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "O recurso foi alterado por outra requisição. Leia de novo e reenvie com a versão atual.");
        problema.setTitle("Conflito de versão");
        return problema;
    }

    /**
     * Chave repetida.
     *
     * @param e exceção lançada pelo Spring Data
     * @return problema com status 409
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ProblemDetail chaveRepetida(DuplicateKeyException e) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Já existe um recurso com este identificador ou valor único.");
        problema.setTitle("Recurso já existe");
        return problema;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> erros = new LinkedHashMap<>();
        for (FieldError erro : ex.getBindingResult().getFieldErrors()) {
            erros.putIfAbsent(erro.getField(), erro.getDefaultMessage());
        }
        ProblemDetail problema = ex.getBody();
        problema.setTitle("Dados inválidos");
        problema.setDetail("Um ou mais campos são inválidos.");
        problema.setProperty("erros", erros);
        return handleExceptionInternal(ex, problema, headers, status, request);
    }
}
