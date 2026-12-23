package br.com.petvetfarma.api.dto;

import java.time.LocalDateTime;

/** Topo fixo da ficha (gap P2). */
public record FichaClinicaDTO(
        String alergias, String problemasAtivos, String usoContinuo, String pendencias, String atualizadoPor,
        LocalDateTime atualizadoEm, Long versao
) {
}
