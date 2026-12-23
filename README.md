# PetVet Farma

Sistema completo para um pet shop de bairro que também é farmácia e clínica veterinária, atendendo
**só cães e gatos**. Feito como projeto de portfólio, com foco em back-end Java e arquitetura.

**[Abrir a demo](https://petvet-farma.vercel.app)** (dados fictícios, salvos só no seu navegador). Contas de teste [mais abaixo](#contas-de-demonstração).

> A loja existe: R. José Barros Magaldi, 15, Jardim São João, São Paulo. Os cadastros, preços e
> clientes do sistema são fictícios.

## Perfis

| Perfil | O que faz |
|---|---|
| Cliente | Cadastra os pets, compra na loja online, reserva produto com sinal, acompanha entrega e vacinas |
| Funcionário | Balcão e caixa, estoque, entregas |
| Veterinária | Prontuário, vacinas, prescrições, termos de consentimento, exames |
| Dono | Tudo acima, mais equipe, taxas, margem de exames e retenção de clientes |

## Stack

- **Back-end:** Java 25, Spring Boot 4.2, Spring Security, JPA/Hibernate, PostgreSQL 17, Flyway, springdoc (Swagger)
- **Front-end:** React 19, TypeScript, Vite, React Router, mobile first
- **Testes:** JUnit 5, Mockito, MockMvc, Testcontainers, Vitest, Testing Library, Playwright
- **CI:** GitHub Actions (back-end, front-end e E2E contra a API real)

## Arquitetura

```
Requisição → Controller → Service → Repository → PostgreSQL
              (HTTP e     (regras e    (Spring Data)
               validação)  transação)
```

- A entidade JPA nunca sai pela API: o controller devolve DTOs (`record`) montados por mappers.
- Os erros saem sempre no mesmo formato (`ErrorResponse`), decididos num único `GlobalExceptionHandler`.
- O schema é versionado pelo Flyway; o Hibernate só valida (`ddl-auto=validate`).
- O front publicado roda em modo mock, com as mesmas rotas e mensagens da API, para a demo funcionar sem servidor.

Decisões registradas em [`docs/decisoes/`](docs/decisoes). Nível de testes e revisão por demanda em [`docs/harness.md`](docs/harness.md).

## Como rodar

Pré-requisitos: Docker, Java 25 e Node 24.

```bash
# API + banco
cd backend && docker compose up --build
# Swagger: http://localhost:8080/swagger-ui.html

# Front ligado à API
cd frontend && npm install && npm run dev
# ou em modo demonstração, sem API
cd frontend && npm run dev:mock
```

### Contas de demonstração

No profile `dev` (docker compose ou `./mvnw spring-boot:run`) e no modo mock, todas com a senha `senha123`:

| Email | Perfil | Começa em |
|---|---|---|
| dono@petvetfarma.dev | Dono | Painel |
| bruno@petvetfarma.dev | Funcionário | Balcão |
| paula@petvetfarma.dev | Veterinária | Clínica |
| ana@petvetfarma.dev | Cliente | Meus pets |

Em produção não há contas demo: o primeiro dono vem de `DONO_EMAIL` e `DONO_SENHA`, e `JWT_SECRET` é obrigatório (veja `backend/.env.example`).

## Testes

```bash
cd backend && ./mvnw test                 # unitários + integração com PostgreSQL real (Testcontainers)
cd frontend && npm test                   # Vitest
cd frontend && npx playwright test        # E2E no modo mock, desktop e celular
cd frontend && E2E_API=1 npx playwright test --project=api   # E2E contra a API real em :8080
```

No CI, o E2E do modo mock roda sobre o build de produção com os cabeçalhos do `vercel.json`, para a CSP não quebrar
uma tela só depois de publicada.

## Segurança e privacidade

- **Fechado por padrão:** rota nova exige login; as públicas são liberadas uma a uma. O perfil é conferido no controller e a
  posse ("esse pet é seu?") no service.
- **Senha e sessão:** BCrypt, bloqueio por tentativas, JWT de 2 horas. Trocar a senha ou desativar a conta invalida os tokens na hora.
- **LGPD:** consentimento para WhatsApp com data; exclusão apaga os dados pessoais de todas as tabelas e mantém o prontuário,
  que a norma do CFMV manda guardar por 5 anos ([decisão 0009](docs/decisoes/0009-privacidade-e-seguranca.md)).
- **Registros que não mudam:** estoque, crédito e prontuário assinado são imutáveis também no banco (triggers).
- **Segredos só por variável de ambiente;** logs sem CPF, telefone, endereço ou dado clínico; nenhum número de cartão passa pela API.

## Publicar a demo (Vercel)

No ar em **https://petvet-farma.vercel.app**. É só o front em modo mock: não precisa de servidor nem de variável de ambiente.

1. [Importe o repositório na Vercel](https://vercel.com/new/import?s=https://github.com/leoschoola/petvet-farma).
2. Em **Root Directory**, escolha `frontend`. O resto (Vite, `npm run build`, `dist`) é detectado sozinho.
3. **Deploy.** Cada push na branch padrão publica de novo.

## Roteiro

| Fase | Entrega | Status |
|---|---|---|
| 0 | Fundação: monorepo, erros padronizados, Flyway, Swagger, CI, dados da loja, front com modo mock | ✅ |
| 1 | Acesso (JWT, 4 perfis), clientes com CPF/CEP/LGPD, pets | ✅ |
| 2 | Catálogo, estoque como livro-razão, lotes e validade (FEFO), granel por kg | ✅ |
| 3 | Balcão (leitor de código, granel, desconto, troco) e caixa diário (sangria, fechamento conferido, taxas de cartão só para o dono) | ✅ |
| 4 | Loja online (carrinho, comprar de novo), reserva com sinal de 20% e trava pessimista, crédito da loja, entrega em 3 km com status e avisos | ✅ |
| 5 | Clínica: prontuário SOAP com assinatura e adendos, vacinas com próxima dose, receita no balcão (controlado só com ela), termos e PDFs, exames terceirizados com margem | ✅ |
| 6 | Retenção: rotinas automáticas (vacina em 7 dias, clientes sumidos 30/60/90), fila de WhatsApp (outbox, envio simulado) e painel do dono com vendas, margem e reposição | ✅ |
| 7 | Acabamento e segurança: exclusão de cadastro (LGPD) preservando o prontuário, troca de senha que derruba tokens antigos, página de privacidade e demo pronta para a Vercel | ✅ |

## Fora do escopo (próximos passos)

| O que falta | Onde entra |
|---|---|
| WhatsApp Cloud API | Outra implementação de `MensageiroWhatsApp`; exige modelos de mensagem aprovados pela Meta |
| Gateway de pagamento real (Pix) | Outra implementação de `GatewayPagamento`, mais um webhook de confirmação |
| Nota fiscal (NF-e/NFC-e) | Módulo novo, a partir da venda e do pedido |
| Assinatura do prontuário com certificado ICP-Brasil | No lugar do login + CRMV |
| Recuperar senha por email | Precisa de um serviço de envio de email |
| API publicada | Imagem Docker pronta (`backend/Dockerfile`); faltam hospedagem, banco gerenciado com backup e contador de login em Redis se houver mais de uma instância |
