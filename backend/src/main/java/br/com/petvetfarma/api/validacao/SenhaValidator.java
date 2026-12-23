package br.com.petvetfarma.api.validacao;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class SenhaValidator implements ConstraintValidator<Senha, String> {

    public static final int MAX_BYTES_BCRYPT = 72;

    /** true se o BCrypt consegue usar a senha inteira. */
    public static boolean cabeNoBcrypt(String senha) {
        return senha.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES_BCRYPT;
    }

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        // Nulo e vazio são problema do @NotBlank.
        return valor == null || valor.isEmpty() || (valor.length() >= 8 && cabeNoBcrypt(valor));
    }
}
