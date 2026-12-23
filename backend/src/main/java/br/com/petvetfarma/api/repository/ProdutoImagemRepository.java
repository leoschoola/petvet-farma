package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.ProdutoImagem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.Set;

public interface ProdutoImagemRepository extends JpaRepository<ProdutoImagem, Long> {

    /** Só os ids, sem os bytes: para dizer na listagem quais produtos têm foto. */
    @Query("select i.produtoId from ProdutoImagem i where i.produtoId in :ids")
    Set<Long> idsComImagem(Collection<Long> ids);
}
