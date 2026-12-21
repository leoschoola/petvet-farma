package br.com.petvetfarma.api.porta;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Implementação simples: consulta os 5 primeiros dígitos do CEP na tabela area_entrega. */
@Component
public class AreaEntregaPorCep implements AreaEntrega {

    private final JdbcTemplate jdbc;

    public AreaEntregaPorCep(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<String> regiaoAtendida(String cep) {
        String digitos = cep == null ? "" : cep.replaceAll("\\D", "");
        if (digitos.length() != 8) {
            return Optional.empty();
        }
        // Parâmetro "?" (bind): o CEP nunca é colado no SQL, então não há SQL injection.
        return jdbc.queryForList("select regiao from area_entrega where cep_prefixo = ?", String.class,
                digitos.substring(0, 5)).stream().findFirst();
    }
}
