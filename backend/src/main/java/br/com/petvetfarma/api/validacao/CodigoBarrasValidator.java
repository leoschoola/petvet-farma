package br.com.petvetfarma.api.validacao;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CodigoBarrasValidator implements ConstraintValidator<CodigoBarras, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        // Vazio = produto sem código (ração a granel, por exemplo).
        return valor == null || valor.isBlank() || Documentos.gtinValido(valor.trim());
    }
}
