# Book Worm API

Backend Spring Boot da loja virtual de livros, gerado a partir de [`openapi.yaml`](openapi.yaml).

- Java 25 (LTS), Spring Boot 3.5, Maven
- PostgreSQL 17 com migrações Flyway (schema + dados de demonstração)
- Autenticação JWT (Bearer), erros em `application/problem+json` (RFC 7807)
- Interface web em React (Vite), compilada pelo Maven e servida pelo próprio Spring Boot

## Como rodar (passo a passo)

### 1. Pré-requisitos

| Ferramenta | Versão | Para quê |
|------------|--------|----------|
| JDK        | 25     | compilar e executar a aplicação |
| Maven      | 3.9+   | build |
| Docker (ou Colima) | qualquer recente | PostgreSQL e testes |
| Internet | — | na 1ª compilação o Maven baixa o Node e as dependências da interface React (nada a instalar) |

Confira as versões instaladas:

```bash
java -version      # deve mostrar 25
mvn -v             # confira também a linha "Java version"
docker ps          # deve responder sem erro
```

> **Atenção:** o Maven usa o JDK indicado por `JAVA_HOME`. Se ele apontar para outra versão (por exemplo, 27),
> a compilação falha com `ExceptionInInitializerError: com.sun.tools.javac.tree.EndPosTable` por causa do Lombok.
> No macOS, selecione o JDK 25 com:
>
> ```bash
> export JAVA_HOME=$(/usr/libexec/java_home -v 25)
> ```

### 2. Entrar na pasta do projeto

O `pom.xml` fica em `bookworm-api/`. Rodar o Maven em outra pasta causa o erro
`No plugin found for prefix 'spring-boot'`.

```bash
cd bookworm-api
```

### 3. Configurar o `.env` e subir o PostgreSQL

As credenciais não ficam no código. Para rodar localmente, basta copiar o modelo. Os valores do
`.env.example` já funcionam em desenvolvimento, sem editar nada:

```bash
cp .env.example .env
```

O `.env` tem só duas variáveis obrigatórias: `DB_PASSWORD` (senha do PostgreSQL, usada pelo Compose para criar o
banco e pela aplicação para conectar) e `JWT_SECRET` (32+ caracteres; `openssl rand -base64 48` gera um). O
`JWT_SECRET` apenas assina os tokens de login da sua própria instância, então cada pessoa usa o seu. Usuário e
nome do banco são fixos (`bookworm`). **Em produção, nunca use os valores do `.env.example`.**

Se a porta 5432 do seu computador estiver ocupada, defina também `DB_PORT=5433` (ou outra livre) no `.env`: o
Compose e a aplicação passam a usar essa porta.

```bash
docker compose up -d
```

Alternativa sem o Compose:

```bash
set -a; source .env; set +a
docker run -d --name bookworm-postgres \
  -e POSTGRES_DB=bookworm -e POSTGRES_USER=bookworm -e POSTGRES_PASSWORD="$DB_PASSWORD" \
  -p "${DB_PORT:-5432}:5432" postgres:17-alpine
```

Confirme que o container está de pé:

```bash
docker ps    # deve listar o bookworm-postgres com status "Up"
```

Se a porta 5432 já estiver em uso, descubra quem a ocupa com `lsof -nP -iTCP:5432 -sTCP:LISTEN` e defina
`DB_PORT` no `.env`, como explicado acima.

### 4. Subir a aplicação

Carregue as variáveis do `.env` no terminal e rode:

```bash
set -a; source .env; set +a
mvn spring-boot:run
```

Na primeira execução o Flyway cria o schema e carrega o catálogo e os cupons. A aplicação está pronta quando
o log mostrar `Started BookwormApplication in ... seconds`.

Alternativa, gerando e executando o jar:

```bash
mvn clean package -DskipTests
set -a; source .env; set +a
java -jar target/bookworm-api-1.0.0.jar
```

### 5. Verificar se está rodando

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/v1/products   # 200 = ok
```

- Interface web: **http://localhost:8080/api/v1/**
- Swagger UI: **http://localhost:8080/api/v1/swagger-ui.html**

O banco nasce sem usuários: crie sua conta em `http://localhost:8080/api/v1/#/register` e depois entre com ela.

### 6. Parar

```bash
# aplicação: Ctrl+C no terminal do Maven
docker compose down          # para o PostgreSQL (acrescente -v para apagar os dados)
```

### Problemas comuns

| Sintoma | Causa e solução |
|---------|-----------------|
| `No plugin found for prefix 'spring-boot'` | Você não está em `bookworm-api/`. Use `cd bookworm-api`. |
| `ExceptionInInitializerError ... EndPosTable` | JDK diferente de 25. Ajuste o `JAVA_HOME` (veja o passo 1). |
| `Connection to localhost:5432 refused` | O PostgreSQL não está ativo. Repita o passo 3. |
| `bookworm.jwt.secret deve ter ao menos 32 caracteres` | `JWT_SECRET` não foi carregado ou é curto demais. Rode `set -a; source .env; set +a` no mesmo terminal. |
| `password authentication failed for user "bookworm"` | O servidor que respondeu em `localhost:5432` não é o container do projeto, ou a senha difere. Veja o diagnóstico abaixo. |
| `Port 8080 was already in use` | Há outra instância rodando. Pare-a ou defina `SERVER_PORT=8081`. |
| Alterações na interface não aparecem | O Spring serve a versão compilada: rode `mvn spring-boot:run` de novo (ou use `npm run dev` em `frontend/`) e recarregue com Cmd+Shift+R. |

**Diagnóstico de `password authentication failed`** (rode na pasta `bookworm-api/`):

```bash
docker ps --filter name=bookworm-postgres      # deve estar "Up (healthy)"
lsof -nP -iTCP:5432 -sTCP:LISTEN               # só o Docker (ou Colima) deve aparecer; outro processo = conflito
set -a; source .env; set +a
docker exec -e PGPASSWORD="$DB_PASSWORD" bookworm-postgres psql -h localhost -U bookworm -d bookworm -c 'select 1'
```

- Se aparecer outro processo na 5432 (por exemplo, um PostgreSQL instalado no Mac), pare-o ou acrescente
  `DB_PORT=5433` ao `.env`, depois rode `docker compose up -d` e recarregue o `.env` (`set -a; source .env; set +a`).
- Se o `psql` do container falhar, o volume foi criado com outra senha: `docker compose down -v` e `docker compose up -d`.
- Se o `psql` funcionar mas a aplicação não, o terminal tem um `DB_PASSWORD` antigo: rode `unset DB_PASSWORD` e
  `set -a; source .env; set +a` de novo.

Configuração por variáveis de ambiente: `DB_PASSWORD` e `JWT_SECRET` (mínimo 32 caracteres) são obrigatórias;
`DB_PORT`, `DB_URL`, `DB_USER` e `SERVER_PORT` são opcionais. Os padrões estão em `src/main/resources/application.yml`.

## Dados iniciais

O seed (`V2__seed.sql`) carrega só catálogo (categorias, marcas, autores e 12 livros) e os cupons: `BOOK10` (10%)
e `EXPIRED5` (expirado). **Não há usuários, endereços, pedidos nem pagamentos.** Cada pessoa cria a própria conta
pelo cadastro (`POST /auth/register`), que gera apenas usuários comuns (`REGISTERED_USER`) com 0 pontos de presente.

Se o seu banco foi criado com uma versão anterior do seed (que tinha usuários), recrie-o com
`docker compose down -v`, porque o checksum do V2 mudou.

## Swagger UI

Exibe o contrato [`openapi.yaml`](openapi.yaml) escrito à mão, que é a fonte da verdade da API. O Maven o copia
para o jar no build, então não há segunda cópia para manter.

Para testar endpoints protegidos: crie uma conta com `POST /auth/register`, execute `POST /auth/login` com ela, copie o
`accessToken`, clique em **Authorize** e cole o token (sem o prefixo `Bearer`). Ele fica salvo entre recarregamentos.

## Interface web

Interface em **React** (Vite + React Router), em `frontend/`. O Maven a compila junto com o backend
(`frontend-maven-plugin`) e a Spring Boot a serve em `/api/v1/`, então não há CORS nem passo extra: basta
`mvn spring-boot:run`. Na primeira compilação o Maven baixa o Node e as dependências do npm (precisa de internet e
leva cerca de 1 minuto); nas seguintes é rápido.

| Tela        | O que faz                                                                         |
|-------------|-----------------------------------------------------------------------------------|
| Catálogo    | Busca, filtros (categoria, marca, formato), ordenação, paginação e recomendados   |
| Produto     | Detalhes, data prevista de entrega, livros relacionados e adicionar ao carrinho   |
| Carrinho    | Alterar quantidade, remover e esvaziar                                            |
| Checkout    | Endereço salvo ou novo, cupom, pontos de presente e totais em tempo real          |
| Pagamento   | Cartão (crédito/débito), UPI ou carteira, com `Idempotency-Key` automática        |
| Pedidos     | Histórico, detalhe, confirmação, "Comprar novamente" e cancelamento em até 48h    |

O token JWT fica no `localStorage`.

### Desenvolvimento da interface

Para editar a interface com recarga automática, deixe o backend rodando e, em outro terminal:

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173 (encaminha /api/v1 para o backend em :8080)
```

Estrutura: `src/pages/` (uma página por tela), `src/components/`, `src/api.js` (cliente HTTP), `src/context.jsx`
(sessão, carrinho e avisos). As rotas usam `HashRouter`, então as URLs ficam como `/api/v1/#/orders`.

### Capas dos livros

O catálogo usa 12 livros reais (migração `V3__cover_urls.sql`) e a capa vem da [Open Library](https://openlibrary.org/dev/docs/api/covers)
pelo ISBN: `https://covers.openlibrary.org/b/isbn/{isbn}-M.jpg?default=false`.

- O parâmetro `default=false` faz a Open Library responder **404** quando não há capa (sem ele devolve um GIF de 1 pixel).
  Nesse caso a interface troca a imagem por uma capa de reserva com o título do livro.
- A API só guarda a URL em `cover_image_url`. O navegador é quem baixa a imagem, então **as capas precisam de internet**.
- Na tela do produto a imagem é pedida no tamanho `-L`.

## Exemplo de fluxo (curl)

```bash
B=http://localhost:8080/api/v1
curl -s -X POST $B/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Maria Silva","email":"maria@exemplo.com","password":"minha-senha-123"}'
TOKEN=$(curl -s -X POST $B/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"maria@exemplo.com","password":"minha-senha-123"}' | jq -r .accessToken)
ADDRESS_ID=$(curl -s -X POST $B/addresses -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"firstName":"Maria","lastName":"Silva","line1":"Rua das Flores, 100","city":"São Paulo","state":"SP","postalCode":"01000-000","country":"BR","phone":"+5511999990000"}' | jq -r .id)

curl -s "$B/products?q=minimalism"                                   # catálogo (público)
curl -s -X POST $B/cart/items -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"productId":"40000000-0000-0000-0000-000000000001","quantity":1}'
curl -s -X POST $B/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"shippingAddressId\":\"$ADDRESS_ID\",\"couponCode\":\"BOOK10\"}"
curl -s -X POST $B/orders/{orderId}/payments -H "Authorization: Bearer $TOKEN" \
  -H 'Idempotency-Key: demo-1' -H 'Content-Type: application/json' \
  -d '{"method":"CREDIT_CARD","cardNumber":"4111111111111111","nameOnCard":"Maria Silva","cvv":"123","expiry":"12/2029"}'
```

## Regras de negócio

- **Totais:** imposto de 5%, frete de R$ 15,00 (grátis a partir de R$ 100,00 ou só com e-books), cupom em %,
  1 ponto de presente = R$ 0,10. Valores em `bookworm.*` no `application.yml`.
- **Checkout:** valida estoque com lock pessimista (sem venda acima do estoque), debita pontos e esvazia o carrinho.
- **Pagamento:** gateway simulado. Cartão terminado em `0002` e UPI iniciado por `fail` são recusados (402).
  `Idempotency-Key` evita cobrança duplicada. Dados do cartão não são armazenados, só o final mascarado.
- **Cancelamento:** somente até 48h após a criação e antes do envio (senão 409). Estorna o pagamento,
  devolve estoque e pontos.
- **Recomendações:** categorias dos livros já comprados; sem histórico (como em toda conta nova), os mais vendidos.

## Testes

Os testes de integração usam Testcontainers (PostgreSQL real) e exigem Docker:

```bash
mvn test
```

Com Colima: `export DOCKER_HOST=unix://$HOME/.colima/default/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock TESTCONTAINERS_RYUK_DISABLED=true`.
