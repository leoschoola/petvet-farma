# 0003: Autenticação com JWT, quatro perfis e dono do dado

**Status:** aceita (20/12/2026) · Harness: alto (permissão de acesso, schema, dados pessoais)

## Contexto

O sistema tem quatro perfis: `DONO`, `FUNCIONARIO`, `VETERINARIO` e `CLIENTE`. Um cliente só pode ver
os próprios pets; a equipe atende qualquer cliente. Clientes também são cadastrados no balcão, sem
conta no app (gap 8: cliente opcional na venda, busca por CPF).

## Decisão

**Usuário e cliente são tabelas separadas.**

- `usuario` é quem faz login (email, senha com BCrypt, perfil, ativo). Toda a equipe e os clientes com app.
- `cliente` é o tutor dos pets (CPF, telefone, endereço, consentimento LGPD). Tem `usuario_id` opcional:
  um cliente cadastrado no balcão existe sem login.
- Assim o balcão cadastra um tutor em 30 segundos, e a mesma pessoa pode criar a conta no app depois.

**Login stateless com JWT.** `POST /auth/login` devolve um token assinado (HS256) com o id e o perfil.
A cada requisição, o `JwtAuthenticationFilter` valida a assinatura e a validade e **busca o usuário no
banco**: um funcionário desativado perde o acesso na hora, sem esperar o token expirar.

**Duas checagens diferentes.**

1. Por perfil: `@PreAuthorize("hasAnyRole('DONO','FUNCIONARIO','VETERINARIO')")` no controller.
2. Por posse: o service confere "esse pet é seu?" e lança `AcessoNegadoException` (403).

**Proteção contra força bruta.** Dois limites, por 15 minutos (429 com `Retry-After`):
5 tentativas do mesmo IP para o mesmo email e 20 tentativas para o mesmo email vindas de qualquer IP.
A tentativa é contada antes de conferir a senha, de forma atômica, para que requisições em paralelo
não passem todas pela checagem. Contadores num cache Caffeine com tamanho máximo (memória limitada).
Em produção o IP vem do `X-Forwarded-For` só através de proxies confiáveis
(`server.forward-headers-strategy=native`), senão o cliente trocaria o IP a cada tentativa.
Risco aceito: com o limite por email, um atacante consegue trancar uma conta por 15 minutos.

**Senha.** De 8 caracteres a 72 bytes em UTF-8 (`@Senha`): o BCrypt só usa os primeiros 72 bytes e o
Spring Security 7 recusa senha maior. "ç" e "ã" contam 2 bytes.

**Primeiro dono.** Criado na subida a partir de `DONO_EMAIL` e `DONO_SENHA` (nunca há senha no código).
Os demais membros da equipe são cadastrados pelo dono em `/equipe`.

**Dados do cliente.** CPF validado pelos dígitos verificadores e guardado só com números, único.
Telefone e CEP também só com números. O consentimento para WhatsApp guarda a data em que foi dado (LGPD).

**Pets.** Só `CAO` ou `GATO` (CHECK no banco e enum no Java). Raça vem de uma tabela própria, com
"SRD (sem raça definida)" para cada espécie, e precisa ser da mesma espécie do pet. Pet não é apagado:
fica inativo, porque o prontuário (fase 5) precisa ser guardado por 5 anos.

## Gaps registrados

- **Cliente do balcão que cria conta no app:** se o CPF já existe sem conta, o cadastro pelo app responde
  409 e orienta a ativar a conta na loja. Ligar automaticamente deixaria qualquer pessoa que souber um
  CPF ver os pets e o endereço de outra. Ativação pelo balcão fica para quando houver envio de código.
- **Cadastro revela se um CPF ou email já existe:** o 409 do `/auth/cadastro` diz "cpf já cadastrado na
  loja". Isso confirma que uma pessoa é cliente da loja. Aceito por agora, porque o cliente precisa saber
  que deve ativar a conta no balcão; a fase 7 adiciona limite de requisições no cadastro.
- **Exclusão (LGPD) com anonimização:** entra na fase 5, junto com o prontuário que precisa ser mantido.
- **Recuperação de senha:** depende de envio de email; fica como próximo passo.
