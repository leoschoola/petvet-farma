package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.TaxaCartao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaxaCartaoRepository extends JpaRepository<TaxaCartao, Long> {

    Optional<TaxaCartao> findByFormaAndParcelas(FormaPagamento forma, short parcelas);

    List<TaxaCartao> findAllByOrderByFormaDescParcelasAsc();
}
