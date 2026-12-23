# PetVet Farma

Sistema de pet shop, farmácia e clínica veterinária (só cães e gatos). Projeto de portfólio do Leo,
que está aprendendo back-end: **explique em português, com foco em back-end e arquitetura**.

Monorepo:
- `backend/`: API REST Spring Boot 4.2, Java 25, PostgreSQL 17, Flyway, springdoc. Testes com JUnit 5, Mockito, MockMvc e Testcontainers.
- `frontend/`: React 19 + TypeScript + Vite, mobile first. Testes com Vitest + Testing Library e Playwright.

Especificação: protótipo v5 aprovado e o doc de gaps/arquitetura (links no README). Plano em fases no README.

## Harness (obrigatório)

Classifique toda demanda como leve, médio ou alto **antes de começar** e siga o checklist de
`docs/harness.md`. Alto = dinheiro, estoque, permissão, schema, dados clínicos ou integração externa.
Decisões de nível alto vão para `docs/decisoes/NNNN-titulo.md`.

Relate testes só como **passou/falhou**, sem prints ou vídeos.

## Back-end: padrões

- Camadas: `controller` (só HTTP + `@Valid`) → `service` (regra, `@Transactional`) → `repository` (Spring Data) → PostgreSQL.
- Injeção pelo construtor (campos `final`). DTOs como `record`, mappers `@Component`. A entidade JPA nunca sai pela API.
- Erros: o service lança `RegraNegocioException` (422), `ConflitoException` (409), `RecursoNaoEncontradoException` (404), `AcessoNegadoException` (403, regra de posse). O `GlobalExceptionHandler` responde sempre `ErrorResponse {timestamp, status, mensagem, caminho}`.
- Segurança fechada por padrão: `anyRequest().authenticated()` e cada rota pública liberada explicitamente no `SecurityConfig`.
- Schema muda **só por nova migração** (`db/migration/V{n}__descricao.sql`). Migração aplicada nunca é editada. `ddl-auto=validate`.
- Enums persistidos com `@Enumerated(EnumType.STRING)` em coluna `VARCHAR`.
- Logs nunca levam dados pessoais (CPF, telefone, endereço, dados clínicos).
- Mensagens de erro em português, minúsculas, sem ponto final.

## Front-end: padrões

- Toda chamada passa por `src/api/config.ts` (`requisicao<T>`), que lança `ErroApi` com a mensagem do back-end.
- **Modo mock** (`VITE_USE_MOCK=true`): `src/api/mock/servidor.ts` responde as mesmas rotas, status e mensagens da API. **Toda mudança de contrato na API deve ser replicada no mock.**
- Visual segue o protótipo: vermelho `#C4161C`, Bricolage Grotesque nos títulos, DM Sans no texto, alvos de toque de 44px, logo sempre clicável voltando ao início. Nada de visual genérico "com cara de IA".
- Fontes e assets servidos pelo próprio site (CSP `'self'` no `vercel.json`).

## Comandos

```bash
# Back-end (precisa de Docker para os testes)
cd backend && ./mvnw test                       # unitários + integração (Testcontainers)
cd backend && docker compose up --build         # API em :8080 + Postgres (Swagger em /swagger-ui.html)
cd backend && ./mvnw spring-boot:run            # API local com profile dev (precisa de um Postgres em :5432)

# Front-end
cd frontend && npm run dev                      # aponta para a API local
cd frontend && npm run dev:mock                 # modo demonstração, sem back-end
cd frontend && npm run lint && npm test         # ESLint + Vitest
cd frontend && npx playwright test              # E2E no mock (desktop e celular)
cd frontend && npm run build && node scripts/servir-build.mjs   # build com os cabeçalhos do vercel.json em :4175
cd frontend && E2E_API=1 npx playwright test --project=api   # E2E contra a API real em :8080
```
