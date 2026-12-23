# 0001: Monorepo com Spring Boot e React (Vite)

**Status:** aceita (19/12/2026)

## Contexto

O projeto é um portfólio: quem avalia precisa ver back-end, front-end e testes num lugar só.
O autor já conhece o padrão do `projeto-template-barbearia` (Spring + React).

## Decisão

- Um repositório com `backend/` (Java 25, Spring Boot 4.2, PostgreSQL 17, Flyway) e `frontend/` (React 19, TypeScript, Vite).
- Front com **Vite** em vez do Create React App, que foi descontinuado em 2025. As variáveis de ambiente usam o prefixo `VITE_`, e os testes unitários usam Vitest (mesma sintaxe do Jest).
- A API não é publicada: roda local com Docker. O front publicado roda em **modo mock**, com as mesmas rotas, status e mensagens da API.
- Injeção de dependência **pelo construtor** (o template usa `@Autowired` em campo). Com o construtor, as dependências ficam `final`, aparecem na assinatura da classe e o teste unitário cria o service com mocks sem subir o Spring.

## Consequências

- Toda mudança de contrato na API precisa ser replicada em `frontend/src/api/mock/`.
- O CI roda os dois lados e um E2E contra a API real.
