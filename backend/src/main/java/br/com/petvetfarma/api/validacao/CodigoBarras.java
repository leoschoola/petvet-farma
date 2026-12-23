package br.com.petvetfarma.api.validacao;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Código de barras GTIN válido (8, 12, 13 ou 14 dígitos com dígito verificador). Nulo passa. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CodigoBarrasValidator.class)
public @interface CodigoBarras {

    String message() default "código de barras inválido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
