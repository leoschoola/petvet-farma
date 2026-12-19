# Harness: leve, médio e alto

Harness é o "cinto de segurança" de cada demanda: quanto planejamento, teste e revisão ela exige
antes de entrar na `main`. Toda issue ou PR é classificada no início e segue o checklist do nível.

## Como classificar

Uma demanda fica no **nível mais alto** em que se encaixar:

- **Alto**: mexe com dinheiro, estoque, permissão de acesso, schema do banco, dados clínicos ou integração externa.
- **Médio**: cria ou muda uma regra de negócio, um endpoint ou uma tela com estado.
- **Leve**: visual, texto, refatoração sem mudar comportamento, documentação.

## O que cada nível exige

| Etapa | Leve | Médio | Alto |
|---|---|---|---|
| Exemplos | Cor do botão, texto, README | Cadastro de pet, filtro da loja, endpoint de listagem | Reserva com sinal, baixa de estoque, perfis e JWT, prontuário, nova migração |
| Planejamento | Nenhum | Um parágrafo no PR: o que muda e por quê | Mini design antes do código (regras, estados, erros esperados) registrado em `docs/decisoes/` |
| Testes unitários | Só se tocar lógica | Service com caminho feliz e erros | Todos os ramos da regra, incluindo bordas (estoque zero, reserva vencida) |
| Testes de integração | Não | Controller com MockMvc: status e mensagem | Fluxo completo no Postgres (Testcontainers), permissão por perfil (403) e concorrência quando houver trava |
| Playwright | Não | O fluxo da tela no modo mock | Fluxo ponta a ponta no mock e na API real, celular e desktop |
| Mock do front | Não | Atualizar se o contrato mudou | Obrigatório e conferido contra a API |
| Revisão | Autorrevisão do diff | `/code-review` nível medium | `/code-review` nível high e `/security-review` |
| Pronto quando | Build passa | Testes do módulo passam | Suíte inteira passa e README/Swagger atualizados |

## No dia a dia

- Cada PR leva o rótulo `harness:leve`, `harness:medio` ou `harness:alto`.
- O resultado dos testes é relatado só como **passou/falhou**, sem prints nem vídeos. Quando algo falha, aparece só o que falhou.
