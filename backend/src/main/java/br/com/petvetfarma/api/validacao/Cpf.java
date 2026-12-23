package br.com.petvetfarma.api.validacao;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotação de validação própria, usada como {@code @NotBlank}: {@code @Cpf String cpf}.
 * O {@code @Valid} no controller roda o {@link CpfValidator} e devolve 400 se falhar.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CpfValidator.class)
public @interface Cpf {

    String message() default "cpf inválido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
