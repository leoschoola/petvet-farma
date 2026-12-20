package br.com.petvetfarma.api.validacao;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CpfValidator implements ConstraintValidator<Cpf, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        // Nulo é problema do @NotBlank: cada anotação cuida de uma coisa.
        return valor == null || Documentos.cpfValido(valor);
    }
}
