package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.CreditoCliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CreditoClienteRepository extends JpaRepository<CreditoCliente, Long> {

    /** Saldo = soma do extrato (como no estoque, nada de coluna "saldo" que pode divergir). */
    @Query("select coalesce(sum(c.valor), 0) from CreditoCliente c where c.cliente.id = :clienteId")
    BigDecimal saldo(@Param("clienteId") Long clienteId);

    List<CreditoCliente> findByClienteIdOrderByCriadoEmDescIdDesc(Long clienteId);
}
