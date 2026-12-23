package br.com.petvetfarma.api.porta;

/**
 * Porta para o WhatsApp. Hoje quem responde é o {@link MensageiroWhatsAppFake}; a WhatsApp Cloud API vira outra
 * classe com o mesmo contrato, sem mexer na fila nem nas regras.
 */
public interface MensageiroWhatsApp {

    /**
     * @param telefone só dígitos, com o código do país (5511...)
     * @param chave    identifica a mensagem: se a mesma chave chegar duas vezes, o provedor pode ignorar a segunda
     * @throws NumeroInvalidoException o número não recebe WhatsApp (não adianta tentar de novo)
     * @throws RuntimeException        qualquer outra falha é passageira e a fila tenta outra vez
     */
    void enviar(String telefone, String texto, String chave);
}
