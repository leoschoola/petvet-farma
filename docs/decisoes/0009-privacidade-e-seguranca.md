# 0009 — Exclusão de cadastro (LGPD), senha e publicação da demo

- **Status:** aceita (Fase 7)
- **Harness:** alto (schema, permissão, dados clínicos). O plano previa médio; subiu porque mexe nesses três.

## Contexto

O cliente pode pedir para apagar os próprios dados (LGPD), mas o CFMV obriga a clínica a guardar o prontuário por pelo menos
5 anos (Res. 1.321/2020, alterada pela 1.653/2025). E vendas, estoque e caixa apontam para o cliente: um `DELETE` quebraria
o histórico da loja. Além disso, a senha da equipe é criada pelo dono e ninguém conseguia trocá-la, o que enfraquece a assinatura
da veterinária: outra pessoa sabia a senha dela.

## Decisões

1. **Excluir é anonimizar.** A linha do cliente fica, os dados pessoais viram nulo e o nome vira "Cadastro removido". O login é
   desligado do cliente e também limpo. `anonimizado_em` e `anonimizado_por` provam que o pedido foi atendido.
2. **Um `CHECK` com dois estados:** cadastro completo, ou anonimizado sem nenhum dado pessoal. As colunas passaram a aceitar nulo, e
   sem o `CHECK` um erro no código poderia gravar um cliente sem CPF.
3. **Cópias em outras tabelas** ficam listadas num lugar só (`AnonimizacaoRepository`): endereço no pedido, texto das mensagens e
   avisos do app. Tabela nova com dado de cliente precisa entrar lá.
4. **O que fica:** prontuário, termos e vacinas, com o nome do tutor que estava na assinatura. Só a veterinária lê o que tem
   esse nome, inclusive a declaração de comparecimento (a carteira de vacinas não identifica ninguém). Os pets são
   arquivados: não recebem lembrete nem atendimento novo, e a clínica ainda os acha pelo nome.
5. **Quem pode:** o próprio cliente ou o dono (a pedido), sempre digitando a própria senha. Funcionário e veterinária não.
6. **Quando não pode (422):** pedido ou reserva em andamento. Crédito na loja não impede, mas a tela avisa quanto se perde.
   Atendimento em rascunho também não: ele guarda o nome do tutor naquela hora e a veterinária ainda assina. Bloquear daria a um
   rascunho esquecido o poder de impedir um direito do cliente.
7. **Mesma trava do pedido** (`SELECT ... FOR UPDATE` no cliente): um pedido feito ao mesmo tempo ou entra antes, e a exclusão
   é recusada, ou espera e não acha mais a conta. Editar o cadastro, incluir pet e pôr mensagem na fila também travam o cliente:
   sem isso, quem leu os dados antes os gravaria de volta depois. A conta de login segue a mesma regra.
8. **`POST /clientes/{id}/anonimizacao`**, não `DELETE`: o recurso não some, e a rota leva a senha no corpo.
9. **Versão da credencial no token.** O JWT não tem "sair": vale até expirar. O token leva `usuario.credencial_versao`, e o filtro, que já
   lia o usuário a cada requisição, compara. Trocar a senha ou desativar a conta soma 1 e derruba os tokens antigos.
   Quem trocou recebe um token novo na resposta.
10. **Conferir a senha usa o limite de tentativas do login** e responde 422, não 401: a sessão continua válida.
11. **Demo na Vercel em modo mock.** O E2E roda sobre o build com os cabeçalhos do `vercel.json` (`scripts/servir-build.mjs`).

## Alternativas descartadas

- **`DELETE` em cascata:** apagaria vendas e prontuário. Um é número da loja, o outro é obrigação legal.
- **Só marcar `ativo = false`:** esconde, mas não apaga. CPF e endereço continuariam no banco.
- **Lista de tokens revogados:** uma tabela ou Redis a mais, para limpar e consultar. O número no usuário resolve com o que já é lido.
- **GitHub Pages:** não aceita cabeçalhos próprios (CSP) nem redirecionar as rotas do React.

## Limites conhecidos

- Backups do banco ainda têm os dados até expirarem. Em produção, a retenção do backup precisa ser curta e documentada.
- O prontuário não é apagado sozinho depois dos 5 anos; falta uma rotina para isso.
- Quem deixou o email copiado em texto livre (observação de um atendimento, por exemplo) não é encontrado pela limpeza.
- Não há "esqueci a senha": exige serviço de email.
