package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.dto.AreaEntregaDTO;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AreaEntregaRepository {

    private final JdbcClient jdbc;

    public AreaEntregaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<AreaEntregaDTO> listar() {
        return jdbc.sql("select cep_prefixo, regiao from area_entrega order by cep_prefixo").query(AreaEntregaDTO.class).list();
    }

    /** Cria ou atualiza num comando só (upsert): por isso o PUT pode ser repetido sem efeito colateral. */
    public void salvar(String prefixo, String regiao) {
        jdbc.sql("""
                insert into area_entrega (cep_prefixo, regiao) values (:prefixo, :regiao)
                on conflict (cep_prefixo) do update set regiao = excluded.regiao""")
                .param("prefixo", prefixo).param("regiao", regiao).update();
    }

    public boolean apagar(String prefixo) {
        return jdbc.sql("delete from area_entrega where cep_prefixo = :prefixo").param("prefixo", prefixo).update() > 0;
    }
}
