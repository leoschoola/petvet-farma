# 0007 — Clínica: prontuário, vacinas, receitas, termos e exames

- **Status:** aceita (Fase 5)
- **Harness:** alto (dados clínicos, permissão, schema, venda de controlado)

## Contexto

A veterinária registra o atendimento no formato SOAP e assina. A Res. CFMV 1.321/2020 (alterada pela
1.653/2025) não permite editar o prontuário depois do atendimento e pede guarda de 5 anos. A receita
precisa chegar ao balcão, cirurgia e eutanásia dependem de termo, e ultrassom e raio-X são feitos por
parceiros, com a margem conferida pelo dono.

## Decisões

1. **Dois estados: RASCUNHO e ASSINADO.** Rascunho se edita; assinado só recebe adendo (outra tabela,
   com autor, CRMV e data). A assinatura desta versão é login + CRMV; ICP-Brasil fica como próximo passo.
2. **Imutabilidade em três camadas:** a entidade recusa (422 com mensagem boa), o service confere autora
   e status, e um trigger no PostgreSQL recusa `UPDATE`/`DELETE` até de quem usar SQL direto. Receita e
   pedidos de exame seguem o pai: só mudam enquanto ele é rascunho.
3. **Trava otimista no rascunho.** Escrever um prontuário leva minutos; segurar uma trava pessimista esse
   tempo todo travaria a linha à toa. A tela envia a `versao` que leu; se outra aba salvou antes, 409. O
   `@Version` cobre o caso de duas gravações no mesmo instante. `atualizado_em` muda em todo salvamento,
   para a versão subir mesmo quando só a receita mudou. Os alertas do pet (alergias, uso contínuo) têm a mesma trava.
4. **Quem vê o quê (gap P7).** Veterinária: tudo. Tutor: só o que foi assinado do próprio pet (rascunho
   responde 404, como se não existisse). Balcão e dono: vacinas, receitas e financeiro, nunca o conteúdo
   clínico. Só a autora edita e assina o próprio rascunho; outra veterinária lê. Pet desativado não abre
   atendimento nem recebe vacina, mas o prontuário continua legível (guarda de 5 anos).
5. **Termo antes do procedimento.** Cirurgia e eutanásia só são assinadas com um termo ASSINADO, do mesmo
   pet e do mesmo tipo. Recusa é registrada com duas testemunhas. O termo é imutável e autoriza um
   procedimento só (índice único parcial).
6. **Receita no balcão, uma vez só.** O item da venda aponta para o item da receita e um índice único
   parcial impede a segunda venda. Vale por 180 dias, para o tutor do pet e até a quantidade receitada.
7. **Controlado só com receita do sistema.** O "receita conferida" do balcão não serve para ele. Guardamos
   apenas o número da notificação do MAPA (gap P5); a emissão continua no sistema oficial. Só o dono tira um
   produto da lista de controlados: senão bastaria desmarcar, vender e marcar de novo.
8. **Exame em duas etapas.** A veterinária pede e indica o parceiro; o dono confirma quem fez e o custo.
   Só exame conferido entra na margem. O preço cobrado é copiado no pedido (mudar a tabela não muda o passado).
9. **PDF no servidor**, com OpenPDF (LGPL). O service monta um `DocumentoPdf` (o que dizer) e só o
   `GeradorPdf` conhece a biblioteca (como desenhar). A fonte vai embutida no
   documento, porque a padrão do PDF some com símbolos como ≤ e ≥. Resposta com `Cache-Control: no-store`.
10. **Logs sem conteúdo clínico:** só ids, tipo e status. A mensagem da regra de negócio também não vai para o
    log, porque pode citar o remédio receitado.
11. **Retrato na assinatura.** Nome e descrição do paciente, nome do tutor e nome do remédio são copiados para
    o prontuário. Mudar o cadastro depois não reescreve um documento assinado.
12. **Vacina não se edita: anula-se.** A anulação é outra linha, com motivo e autora. A dose anulada fica no
    histórico da clínica, some da carteira do tutor e sai dos lembretes.
13. **Vacinas em grupos.** V8 e V10 se substituem, V4 e V5 também: a dose mais nova do grupo é a que gera
    lembrete. **Confirmar com a veterinária da loja.**

## Consequências e gaps

- Receita vendida em parte conta como usada: o saldo não fica para depois.
- A saída na declaração de comparecimento é a hora da assinatura; se a veterinária assinar mais tarde, sai essa hora.
- A anonimização do cadastro mantendo o prontuário (gap P8) entra na Fase 7, com a revisão de LGPD.
  O retrato guarda o nome do tutor no prontuário: a base legal é a guarda obrigatória, e a Fase 7 precisa tratar isso.
- O cálculo de lembretes de vacina já existe; o envio por WhatsApp é da Fase 6.
