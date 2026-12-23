package br.com.petvetfarma.api.validacao;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Senha nova: de 8 caracteres a 72 BYTES. O limite é do BCrypt, que só olha os primeiros
 * 72 bytes (e o Spring Security 7 recusa senha maior com erro). "ç" e "ã" ocupam 2 bytes em
 * UTF-8, por isso {@code @Size(max = 72)}, que conta caracteres, não basta.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SenhaValidator.class)
public @interface Senha {

    String message() default "a senha precisa ter de 8 a 72 caracteres (letras com acento contam 2)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
