package br.com.petvetfarma.api.porta;

import java.util.Optional;

/**
 * Responde se a loja entrega num CEP. Hoje é uma tabela de começos de CEP (~3 km da loja); um dia
 * pode virar distância real calculada por um serviço de mapas, sem mudar quem usa a interface.
 */
public interface AreaEntrega {

    /** A região atendida, ou vazio se o CEP fica fora do raio de entrega. */
    Optional<String> regiaoAtendida(String cep);
}
