# 0002: Testes de integração com Testcontainers (PostgreSQL real)

**Status:** aceita (19/12/2026)

## Contexto

O template usa H2 em modo PostgreSQL. O H2 imita o Postgres, mas não é ele: tipos, travas
(`SELECT ... FOR UPDATE`), funções de data e índices parciais se comportam diferente. Este projeto
depende justamente disso na reserva com trava pessimista e na baixa de lotes por validade (FEFO).

## Decisão

Os testes de integração sobem um **PostgreSQL 17 de verdade** num container Docker com Testcontainers.
O `@ServiceConnection` liga o datasource ao container sem nenhuma URL escrita no teste, e o
contexto do Spring (e o container) é reaproveitado entre as classes de teste.

## Consequências

- Rodar `./mvnw test` exige Docker na máquina. O GitHub Actions já tem.
- A suíte fica alguns segundos mais lenta na primeira classe, enquanto o container sobe.
- O que passa no teste é o mesmo banco que roda em produção.

## Exemplo do que isso já pegou

Na primeira execução, a migração criava `cep CHAR(8)` e a entidade esperava `VARCHAR(8)`. O
`ddl-auto=validate` do Hibernate travou a subida da aplicação no teste, contra o Postgres real.
