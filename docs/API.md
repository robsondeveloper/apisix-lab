# APISIX Lab — contrato da API REST

Backend Quarkus em `http://localhost:28480`. Todos os recursos ficam sob **`/v1`**: `/v1/rotas` é o backend
(porta 28480). O `caminho` de cada `Chamada` mostrada no terminal é a URL **no servidor chamado**:
`/apisix/admin/routes/lab-produtos` (Admin API, porta 39180), `/whoami/` (gateway, porta 39080),
`/v1/healthcheck` (Control API, porta 9090, só na rede interna), `/v3/kv/range` (etcd), `/realms/lab/...`
(Keycloak, porta 38401), `/v1/policies/lab-gateway` (OPA). Swagger e health check do backend ficam em
`http://localhost:28480/q/...`.

O backend fala com todos por **HTTP puro** (`java.net.http.HttpClient`, sem SDK), e com o Valkey pelo
`quarkus-redis-client`. Cada operação passa por um ponto único de instrumentação e vira uma `Chamada`.
O backend também faz dois papéis que o **APISIX** consome:

| Papel | Endpoint | Quem chama |
|---|---|---|
| Receptor do `http-logger` | `POST /v1/receptor/logs` (array JSON, em lote) | o APISIX, a cada lote |
| Receptor do `proxy-mirror` | `ANY /v1/receptor/espelho/**` | o APISIX, uma cópia por requisição espelhada |

Esses dois endpoints respondem sem envelope (o APISIX descarta a resposta). O APISIX os acessa por
`http://backend:28480`, a rede interna do compose, e nunca por `localhost`. O que chega é repassado ao
navegador pelo SSE `GET /v1/receptor/eventos`.

## Envelope didático

Toda resposta de sucesso vem embrulhada em `Resultado<T>`:

```jsonc
{
  "dados": { /* T */ },
  "chamadas": [ /* Chamada[] — na ordem em que aconteceram */ ],
  "duracaoMs": 14.7            // duração total da requisição no backend
}
```

```jsonc
// Admin API do APISIX
{
  "alvo": "APISIX_ADMIN",
  "cli": "curl -s -X PUT http://localhost:39180/apisix/admin/routes/lab-produtos -H \"X-API-KEY: lab-••••\" -H \"Content-Type: application/json\" -d '{\"uri\":\"/produtos/*\",...}'",
  "metodo": "PUT",
  "caminho": "/apisix/admin/routes/lab-produtos",
  "status": 200,
  "duracaoMs": 4.2,
  "identidade": "admin key (role admin)",
  "cabecalhos": ["X-API-KEY: lab-••••"],
  "corpo": "{\"uri\":\"/produtos/*\",\"methods\":[\"GET\"],\"upstream_id\":\"lab-whoami\"}",
  "resposta": "{\"key\":\"/apisix/routes/lab-produtos\",\"value\":{...}}",
  "erro": null                 // null no sucesso e nos status que o backend esperava
}
// Requisição de teste ATRAVÉS do gateway (com os cabeçalhos de resposta que importam)
{ "alvo": "GATEWAY", "cli": "curl -i http://localhost:39080/limites/",
  "metodo": "GET", "caminho": "/limites/", "status": 429, "identidade": "cliente anônimo",
  "cabecalhos": ["← X-RateLimit-Limit: 5", "← X-RateLimit-Remaining: 0", "← Server: APISIX/3.21.0"], ... }
// Control API (só na rede interna: o comando roda dentro do container)
{ "alvo": "APISIX_CONTROL", "cli": "docker exec apisix-lab-apisix curl -s http://127.0.0.1:9090/v1/healthcheck",
  "metodo": "GET", "caminho": "/v1/healthcheck", "status": 200, "identidade": "anônimo (rede interna)", ... }
// etcd (gateway HTTP/JSON da API v3: chaves e valores em base64)
{ "alvo": "ETCD", "cli": "docker exec -it apisix-lab-etcd etcdctl get /apisix/routes/lab-produtos",
  "metodo": "POST", "caminho": "/v3/kv/range", "status": 200, "identidade": "anônimo (etcd sem auth)",
  "corpo": "{\"key\":\"L2FwaXNpeC9yb3V0ZXMvbGFiLXByb2R1dG9z\"}  # key = /apisix/routes/lab-produtos", ... }
// Valkey (comandos do protocolo RESP)
{ "alvo": "VALKEY", "cli": "docker exec -it apisix-lab-valkey valkey-cli --scan --pattern 'plugin-limit-count*'",
  "metodo": "SCAN", "caminho": "0 MATCH plugin-limit-count* COUNT 100", "status": null, "identidade": "default (sem senha)", ... }
// Keycloak (token endpoint e Admin API) e OPA (API REST)
{ "alvo": "KEYCLOAK", "cli": "curl -s -X POST http://localhost:38401/realms/lab/protocol/openid-connect/token -d 'grant_type=password&client_id=teste-ropc&username=bruno&password=senh••••'", ... }
{ "alvo": "OPA", "cli": "docker exec apisix-lab-opa wget -qO- --post-data '{\"input\":{...}}' http://127.0.0.1:8181/v1/data/lab/gateway", ... }
// Algo que o APISIX enviou ao backend (chega pelo SSE /v1/receptor/eventos e vai para o terminal)
{ "alvo": "EVENTO", "cli": "curl -sN http://localhost:28480/v1/receptor/eventos",
  "metodo": "EVENTO", "caminho": "POST /v1/receptor/logs (3 registros)", "status": 200, "identidade": "APISIX (http-logger)", ... }
```

| Alvo | `metodo` | `caminho` | `status` |
|---|---|---|---|
| `APISIX_ADMIN`, `APISIX_CONTROL`, `GATEWAY`, `KEYCLOAK`, `OPA`, `ETCD` | verbo HTTP | path + query no servidor | status HTTP |
| `VALKEY` | comando (`SCAN`, `GET`, `TTL`, `TYPE`, `HGETALL`) | argumentos | `null` |
| `EVENTO` | `EVENTO` | o que o APISIX enviou (`POST /v1/receptor/logs`, `GET /v1/receptor/espelho/canary/`) | status devolvido ao APISIX |

### Mascaramento

Aparecem como os 4 primeiros caracteres + `••••` (valores com menos de 8 caracteres viram `••••`):
cabeçalhos `X-API-KEY`, `apikey` e `Authorization`; campos `secret`, `password`, `client_secret`, `token`,
`access_token`, `id_token`, `refresh_token`, `admin_key`, `private_key`; `key` dentro do `key-auth` (fora dele,
`key` é a variável do limite ou do hash, e fica visível); `value` das credenciais `password`/`secret`; e
**qualquer valor com formato de JWT**. A Admin API devolve as credenciais dos consumers **decifradas** (o
backend as mascara); no etcd elas ficam cifradas pelo `data_encryption` (`$ENC$v1$…`), e esses valores aparecem
como estão, porque não são o segredo.
`corpo` e `resposta` são truncados em 4.000 caracteres, com o sufixo `… (+N caracteres)`.

Exceções didáticas: `POST /v1/autenticacao/jwt` e `POST /v1/autenticacao/keycloak/token` devolvem o token
inteiro em `dados` (a tela mostra cabeçalho e payload e o usa nas requisições pelo gateway); o terminal
continua mascarado.

### Erros

```jsonc
{ "status": 400, "mensagem": "O APISIX recusou: invalid configuration: property \"uri\" validation failed", "chamadas": [ /* até o erro */ ] }
```

| Situação | Status |
|---|---|
| Validação (Bean Validation) | 400 — formato padrão do Quarkus (`violations[]`), sem `chamadas` |
| Corpo que não é JSON válido | 400 — `"JSON inválido no corpo da requisição: …"` |
| Admin API recusou (schema inválido, plugin desconhecido), OPA recusou a política, bloqueio do console | 400, com a mensagem original |
| Admin key errada / IP fora de `allow_admin` | 401 / 403 |
| Objeto não existe (rota, upstream, chave no etcd) | 404 |
| APISIX, etcd, Keycloak, OPA ou Valkey fora do ar | 503, com mensagem que orienta o aluno |
| Timeout | 504 |

Requisições **pelo gateway** nunca viram erro: 401, 403, 429, 502, 503 e 504 do gateway são o resultado
que o roteiro quer mostrar, e voltam em `dados.status`.

Datas em ISO-8601 (`2026-12-12T15:04:05Z`). Durações em segundos inteiros (`janelaSegundos`).

---

## Tipos comuns

```ts
// Uma requisição feita pelo backend através do gateway (porta 39080)
interface RespostaGateway {
  metodo: string; caminho: string;          // "GET", "/whoami/"
  status: number; duracaoMs: number;
  cabecalhos: Record<string, string>;       // cabeçalhos de resposta relevantes (Server, X-RateLimit-*, X-Request-Id, X-Gateway, X-APISIX-Upstream-Status...)
  corpo: string | null;                     // texto da resposta (truncado em 4.000 caracteres)
  servidor: string | null;                  // "v1" ou "v2" quando o whoami respondeu (linha "Name:")
  recusadaPeloGateway: boolean;             // true quando a resposta saiu do APISIX sem chegar ao upstream
}
// Várias requisições seguidas (ou simultâneas)
interface Rajada {
  total: number; duracaoMs: number;
  porStatus: Record<string, number>;        // { "200": 5, "429": 5 }
  porServidor: Record<string, number>;      // { "v1": 15, "v2": 5 }
  respostas: RespostaGateway[];             // na ordem de envio
}
interface ChaveEtcd {
  chave: string;                            // "/apisix/routes/lab-produtos"
  valor: unknown;                           // JSON decodificado (base64 → texto → JSON)
  createRevision: number; modRevision: number; versao: number;
  revisaoCluster: number;                   // header.revision do etcd
}
```

---

## Sistema — `/v1/sistema`

### `GET /v1/sistema/saude` → `Resultado<Saude>`
Badge de status (o frontend chama em silêncio a cada 15 s). **Nunca falha.** Lê a rota `lab-whoami` na Admin
API (a versão vem do cabeçalho `Server`), confere a global rule `lab-observabilidade` e a política `lab-gateway`
no OPA (que guarda as políticas só em memória e as perde quando o container é recriado).
```jsonc
{ "estado": "ATIVO", "versao": "3.21.0", "latenciaMs": 3.1, "detalhe": "APISIX e etcd no ar; objetos do lab presentes" }
// estado: "ATIVO" | "DEGRADADO" (APISIX no ar, mas falta um objeto do lab ou a política do OPA: use Preparar) | "INDISPONIVEL"
```

### `GET /v1/sistema/status` → `Resultado<Status>`
Visão geral da tela Início: `GET /apisix/admin/plugins/list`, contagem de rotas, upstreams, serviços,
consumers, global rules e plugin configs (Admin API), `range /apisix/` com `keys_only` (etcd) e um teste
de cada dependência.
```jsonc
{
  "apisix": { "versao": "3.21.0", "plugins": 112, "rotas": 3, "upstreams": 2, "servicos": 0,
              "consumers": 2, "globalRules": 1, "pluginConfigs": 1 },
  "etcd": { "revisao": 57, "chaves": 14, "porTipo": { "routes": 3, "upstreams": 2, "consumers": 2 } },
  "dependencias": [ { "nome": "Keycloak", "disponivel": true, "detalhe": "realm lab" } ],
  "eventosRecebidos": 0
}
```

### `POST /v1/sistema/preparar` → `Resultado<Preparacao>`
Cria (de forma idempotente, `PUT` com id fixo, comparando antes) tudo o que o lab usa. Roda sozinho na
subida (`lab.inicializar=true`). Na segunda execução, todos os passos dizem `JA_EXISTIA`.
```jsonc
{ "passos": [ { "descricao": "Upstream lab-whoami (whoami-v1:80 e whoami-v2:80, roundrobin)", "situacao": "CRIADO" } ] }
// situacao: "CRIADO" | "JA_EXISTIA" | "ATUALIZADO"
```
28 passos: upstreams `lab-whoami` (timeout de conexão de 2 s), `lab-httpbin`, `lab-whoami-v1`, `lab-whoami-v2` e
`lab-resiliencia`; global rule `lab-observabilidade`; plugin config `lab-padrao`; consumers `lab-ana` (key-auth +
basic-auth) e `lab-app` (jwt-auth); rotas fixas `lab-whoami` e `lab-httpbin` e as editáveis `lab-plugins`,
`lab-limites`, `lab-auth`, `lab-opa`, `lab-canary` e `lab-resiliencia`; no Keycloak, realm `lab`, papéis,
clients `lab-gateway`, `teste-ropc` e `teste-ropc-curto` (os dois com o *audience mapper* que põe `lab-gateway`
no `aud`, exigido pela introspecção do Keycloak 26) e usuários `ana`, `bruno`, `carla`; política OPA
`lab-gateway`. Objetos editáveis só são criados quando faltam: o preparar não desfaz o que o aluno mudou.

### `POST /v1/sistema/recriar` → `Resultado<Preparacao>`
Apaga só os objetos do APISIX com id `lab-*` ou `teste-*` (rotas, serviços, upstreams, consumers,
global rules, plugin configs), o realm `lab` e a política `lab-gateway`, limpa os receptores e roda o preparar.

### `GET /v1/sistema/credenciais` → `Resultado<Credenciais>`
```jsonc
{
  "enderecos": [ { "nome": "Gateway", "url": "http://localhost:39080" } ],
  "adminKey": "lab-admin-key-estudo",       // APENAS PARA ESTUDO
  "personas": [ { "usuario": "ana", "senha": "senha-ana-123", "papel": "gerente", "descricao": "lê, cria e apaga pedidos" } ],
  "consumers": [ { "username": "lab-ana", "plugins": ["key-auth", "basic-auth"], "credencial": "apikey: chave-da-ana" } ],
  "comandos": [ "curl -s -H 'X-API-KEY: lab-admin-key-estudo' http://localhost:39180/apisix/admin/routes | jq" ]
}
```

---

## Gateway — `/v1/gateway` (usado por todas as telas)

### `POST /v1/gateway/requisicao` → `Resultado<RespostaGateway>`
Uma requisição pelo gateway (`curl -i http://localhost:39080<caminho>`).
```jsonc
// request
{ "metodo": "GET", "caminho": "/whoami/", "cabecalhos": { "X-Canary": "sim" }, "corpo": null }
```

### `POST /v1/gateway/rajada` → `Resultado<Rajada>`
`quantidade` requisições iguais (1 a 100). `concorrentes: true` dispara todas ao mesmo tempo (para
`limit-conn` e `limit-req`); senão vão em sequência. O terminal recebe uma chamada por requisição.
```jsonc
{ "metodo": "GET", "caminho": "/whoami/", "quantidade": 20, "concorrentes": false, "cabecalhos": {} }
```

---

## etcd — `/v1/etcd`

### `GET /v1/etcd/chaves?prefixo=/apisix/routes` → `Resultado<ListaEtcd>`
`POST /v3/kv/range` com `range_end` = prefixo + 1 e `keys_only` (`etcdctl get <prefixo> --prefix --keys-only`).
```jsonc
{ "prefixo": "/apisix/routes", "revisao": 57, "chaves": [ { "chave": "/apisix/routes/lab-whoami", "modRevision": 12, "versao": 1 } ] }
```

### `GET /v1/etcd/chave?chave=/apisix/routes/lab-produtos` → `Resultado<ChaveEtcd>`
404 se a chave não existe.

---

## Rotas, serviços e upstreams — `/v1/rotas` (módulo 2)

### `GET /v1/rotas` → `Resultado<Recursos>`
```jsonc
{
  "rotas": [ { "id": "lab-produtos", "uri": "/produtos/*", "metodos": ["GET"], "host": null,
               "upstreamId": "lab-whoami", "servicoId": null, "pluginConfigId": null, "plugins": [],
               "atualizadaEm": "2026-12-12T15:04:05Z" } ],
  "upstreams": [ { "id": "lab-whoami", "tipo": "roundrobin", "nos": { "whoami-v1:80": 1, "whoami-v2:80": 1 } } ],
  "servicos": [ { "id": "lab-loja", "upstreamId": "lab-httpbin", "plugins": ["proxy-rewrite"] } ]
}
```

### `PUT /v1/rotas/{id}` → `Resultado<RotaGravada>`
`id` com prefixo `lab-` ou `teste-`. Exatamente um entre `upstreamId` e `servicoId`.
```jsonc
// request
{ "uri": "/produtos/*", "metodos": ["GET"], "host": null, "upstreamId": "lab-whoami", "servicoId": null }
// dados
{ "id": "lab-produtos", "enviado": { /* JSON enviado à Admin API */ }, "gravado": { /* value devolvido */ },
  "etcd": { /* ChaveEtcd lida logo depois */ } }
```

### `DELETE /v1/rotas/{id}` → `Resultado<Remocao>`

### `PUT /v1/rotas/servicos/{id}` → `Resultado<unknown>`
Serviço = upstream + plugins reaproveitados por várias rotas.
```jsonc
{ "upstreamId": "lab-httpbin", "prefixoRemovido": "/loja" }   // prefixoRemovido → proxy-rewrite.regex_uri
```

### `DELETE /v1/rotas/servicos/{id}` → `Resultado<Remocao>`

---

## Balanceamento e health checks — `/v1/balanceamento` (módulo 3)

### `GET /v1/balanceamento` → `Resultado<Balanceamento>`
Upstream `lab-whoami` (Admin API) + estado dos nós pela Control API (`GET /v1/healthcheck/upstreams/lab-whoami`).
```jsonc
{
  "tipo": "roundrobin", "chave": null, "pesos": { "whoami-v1:80": 1, "whoami-v2:80": 1 },
  "healthCheckAtivo": false, "healthCheckPassivo": false,
  "nos": [ { "no": "whoami-v1:80", "ip": "172.18.0.4", "estado": "healthy",
             "contadores": { "success": 3, "http_failure": 0, "tcp_failure": 0, "timeout_failure": 0 } } ]
  // nos fica vazio enquanto não houver health check configurado (o APISIX só cria o checker com checks)
  // e perde o nó cujo nome deixa de resolver no DNS (docker compose stop); pause mantém o nó, unhealthy
}
```

### `PUT /v1/balanceamento` → `Resultado<Balanceamento>`
`PATCH /apisix/admin/upstreams/lab-whoami`.
```jsonc
{ "tipo": "roundrobin", "pesoV1": 3, "pesoV2": 1, "chave": "remote_addr", "healthCheckAtivo": true, "healthCheckPassivo": false }
// tipo: roundrobin | chash | least_conn | ewma. chave (só chash): remote_addr (hash_on vars) |
// http_x_cliente (vira hash_on header + key X-Cliente: o schema não aceita http_* em hash_on vars).
// healthCheckPassivo liga o ativo junto (o APISIX exige checks.active quando há checks.passive).
```

---

## Plugins e transformação — `/v1/plugins` (módulo 4)

### `GET /v1/plugins` → `Resultado<EstadoPlugins>`
```jsonc
{
  "disponiveis": ["real-ip", "request-id", "..."],
  "rota": { /* plugins da rota lab-plugins (/plugins/* → httpbin) */ },
  "pluginConfigId": "lab-padrao",            // ou null quando a rota não usa
  "pluginConfig": { /* plugins de lab-padrao */ },
  "globalRule": { /* plugins de lab-plugins-global */ } // null quando não existe
}
```

### `PUT /v1/plugins/rota` → `Resultado<EstadoPlugins>`
```jsonc
{ "cabecalhoUpstream": { "nome": "X-Loja", "valor": "lab" },      // proxy-rewrite.headers.set (ou null)
  "cabecalhoResposta": { "nome": "X-Gateway", "valor": "rota" },  // response-rewrite.headers.set (ou null)
  "cors": true, "usarPluginConfig": true }
```

### `PUT /v1/plugins/global` → `Resultado<EstadoPlugins>`
Global rule `lab-plugins-global` com `response-rewrite` (`X-Gateway: <valor>`); `ativo: false` a remove.
```jsonc
{ "ativo": true, "valor": "global" }
```

### `GET /v1/plugins/schema/{nome}` → `Resultado<unknown>`
`GET /apisix/admin/plugins/{nome}`: o JSON Schema do plugin na versão em execução.

---

## Rate limiting — `/v1/limites` (módulo 5)

### `GET /v1/limites` → `Resultado<EstadoLimites>`
```jsonc
{ "plugin": "limit-count", "configuracao": { /* plugins da rota lab-limites (/limites/* → whoami) */ } }
```

### `PUT /v1/limites` → `Resultado<EstadoLimites>`
```jsonc
{ "plugin": "limit-count",          // limit-count | limit-req | limit-conn
  "politica": "redis",              // limit-count: local | redis
  "quantidade": 5, "janelaSegundos": 60,        // limit-count
  "taxa": 1, "burst": 3,                        // limit-req (req/s e excedente que espera)
  "conexoes": 2 }                               // limit-conn (simultâneas; burst 0)
```

### `GET /v1/limites/valkey` → `Resultado<ChaveValkey[]>`
`SCAN` + `TYPE` + `GET`/`HGETALL` + `TTL` das chaves de limite no Valkey.
```jsonc
[ { "chave": "plugin-limit-count…", "tipo": "string", "valor": "3", "ttlSegundos": 54 } ]
```

---

## Autenticação — `/v1/autenticacao` (módulo 6)

### `GET /v1/autenticacao` → `Resultado<EstadoAutenticacao>`
```jsonc
{ "modo": "key-auth", "validacao": null, "esconderCredencial": true,
  "rota": { /* plugins da rota lab-auth (/auth/* → httpbin) */ },
  "consumers": [ { "username": "lab-ana", "plugins": ["basic-auth", "key-auth"] } ] }
```

### `PUT /v1/autenticacao` → `Resultado<EstadoAutenticacao>`
```jsonc
{ "modo": "openid-connect",        // nenhum | key-auth | basic-auth | jwt-auth | openid-connect
  "validacao": "jwks",             // openid-connect: jwks | introspeccao
  "esconderCredencial": true }     // hide_credentials (key-auth, basic-auth, jwt-auth)
```

### `POST /v1/autenticacao/jwt` → `Resultado<TokenGerado>`
Assina um JWT HS256 com o segredo do consumer `lab-app` (o `jwt-auth` não tem mais endpoint de assinatura).
```jsonc
// request
{ "expiraEmSegundos": 300 }
// dados (token inteiro: exceção didática)
{ "token": "eyJhbGciOiJIUzI1NiIs…", "cabecalho": { "alg": "HS256", "typ": "JWT" }, "payload": { "key": "lab-app-chave", "exp": 1797134438 } }
```

### `POST /v1/autenticacao/keycloak/token` → `Resultado<TokenGerado>`
Token de usuário pelo client `teste-ropc` (*direct access grants*). `curto: true` usa o client
`teste-ropc-curto` (token de 5 s) e espera ele vencer antes de devolver.
```jsonc
{ "usuario": "bruno", "curto": false }
```

### `POST /v1/autenticacao/comparar` → `Resultado<Comparacao>`
Liga `openid-connect` com JWKS e, em 5 rodadas, pede um token novo da persona e faz 4 requisições com ele;
repete com introspecção e restaura a rota. Separa a **primeira** requisição de cada token das **seguintes**: o
plugin guarda em cache o resultado da introspecção até o `exp` do token (`introspection_interval` 0), então só a
primeira vai ao Keycloak.
```jsonc
// request
{ "usuario": "bruno" }
// dados (médias em ms; status somado das 20 requisições de cada modo)
{ "jwks":         { "primeiraMs": 2.7, "seguintesMs": 1.3, "status": { "200": 20 } },
  "introspeccao": { "primeiraMs": 6.3, "seguintesMs": 1.4, "status": { "200": 20 } } }
```

---

## Autorização com OPA — `/v1/opa` (módulo 7)

### `GET /v1/opa` → `Resultado<EstadoOpa>`
```jsonc
{ "politica": "package lab.gateway\n…", "rota": { /* plugins da rota lab-opa (/opa/* → httpbin /anything/*), client_secret mascarado */ } }
```

### `PUT /v1/opa/politica` → `Resultado<EstadoOpa>`
`PUT /v1/policies/lab-gateway` (texto Rego). 400 com a linha do erro quando não compila.
```jsonc
{ "rego": "package lab.gateway\n…" }
```

### `POST /v1/opa/politica/restaurar` → `Resultado<EstadoOpa>`

### `POST /v1/opa/testar` → `Resultado<TesteOpa>`
Obtém o token da persona, monta o **input** no formato que o plugin `opa` envia, pergunta ao OPA
(`POST /v1/data/lab/gateway`) e faz a mesma requisição pelo gateway.
```jsonc
// request
{ "usuario": "carla", "metodo": "DELETE", "caminho": "/opa/pedidos/1" }
// dados
{ "input": { "type": "http", "request": { "method": "DELETE", "path": "/opa/pedidos/1", "headers": { "authorization": "Bearer eyJh••••" } }, "route": { } },
  // só allow, reason, status_code e headers (a decisão inteira traria token e claims)
  "decisao": { "allow": false, "reason": "carla (cliente) não pode DELETE em pedidos: só GET", "status_code": 403,
               "headers": { "X-Usuario": "carla", "X-Papeis": "cliente" } },
  "gateway": { /* RespostaGateway */ } }
```

---

## Canary e tráfego — `/v1/canary` (módulo 8)

### `GET /v1/canary` → `Resultado<EstadoCanary>`
```jsonc
{ "modo": "peso", "pesoV2": 10, "upstreamAtivo": "v1", "espelho": false, "rota": { /* rota lab-canary (/canary/*) */ } }
```

### `PUT /v1/canary` → `Resultado<EstadoCanary>`
```jsonc
{ "modo": "peso",          // peso (traffic-split por peso) | cabecalho (X-Canary: sim → v2) | blue-green (troca o upstream da rota)
  "pesoV2": 10,            // 0 a 100 (modo peso)
  "upstreamAtivo": "v2",   // v1 | v2 (modo blue-green)
  "espelho": true }        // proxy-mirror → http://backend:28480/v1/receptor/espelho
```

---

## Resiliência — `/v1/resiliencia` (módulo 9)

### `GET /v1/resiliencia` → `Resultado<EstadoResiliencia>`
```jsonc
{ "timeoutSegundos": 1, "retries": 0, "disjuntor": true, "falhas": 3, "maxDisjuntorSegundos": 10, "codigoDisjuntor": 503,
  "rota": { /* rota lab-resiliencia (/resiliencia/* → httpbin) */ }, "upstream": { /* upstream lab-resiliencia */ } }
```

### `PUT /v1/resiliencia` → `Resultado<EstadoResiliencia>`
```jsonc
{ "timeoutSegundos": 1, "retries": 1, "disjuntor": true, "falhas": 3, "maxDisjuntorSegundos": 10, "codigoDisjuntor": 503 }
```

---

## Observabilidade — `/v1/metricas` (módulo 10)

### `GET /v1/metricas` → `Resultado<Metricas>`
`GET http://apisix:29091/apisix/prometheus/metrics`, lido com um parser do formato de exposição e agregado por
rota. O APISIX recalcula as métricas a cada `refresh_interval` (2 s no lab): tráfego de agora aparece na próxima
leitura.
```jsonc
{
  // Serie = { rota, rotulo, valor }
  "status":   [ { "rota": "lab-limites", "rotulo": "429", "valor": 5 } ],          // apisix_http_status por code
  "latencia": [ { "rota": "lab-whoami", "rotulo": "request", "valor": 2.55 } ],    // média sum/count por type (request | upstream | apisix), em ms
  "banda":    [ { "rota": "lab-whoami", "rotulo": "egress", "valor": 9120 } ],     // apisix_bandwidth por type, em bytes
  "etcdAlcancavel": true,
  "conexoes": { "accepted": 522, "active": 3, "handled": 522, "reading": 0, "writing": 3, "waiting": 0 },
  "linhas": 412,
  "texto": "# HELP apisix_bandwidth …"         // truncado em 4.000 caracteres
}
```

### `GET /v1/metricas/logger` → `Resultado<Logger>` · `PUT /v1/metricas/logger` → `Resultado<Logger>`
Global rule `lab-logs` com `http-logger` (`uri: http://backend:28480/v1/receptor/logs`, `concat_method: json`).
`ativo: false` apaga a global rule.
```jsonc
// request (lote e esperaSegundos opcionais: 5 e 3)
{ "ativo": true, "lote": 5, "esperaSegundos": 3 }   // batch_max_size e inactive_timeout
// dados
{ "ativo": true, "lote": 5, "esperaSegundos": 3 }
```

---

## Receptor — `/v1/receptor` (consumido pelo APISIX)

| Endpoint | Função |
|---|---|
| `POST /v1/receptor/logs` | Recebe um lote do `http-logger` (array JSON). Sem envelope |
| `ANY /v1/receptor/espelho/{caminho}` | Recebe uma cópia do `proxy-mirror`. Sem envelope |
| `GET /v1/receptor/eventos` | SSE (`text/event-stream`) com `EventoReceptor` e um `PING` a cada 20 s |
| `GET /v1/receptor` → `Resultado<Recebidos>` | Últimos 500 logs e últimas 500 cópias, mais recentes primeiro |
| `DELETE /v1/receptor` → `Resultado<Recebidos>` | Esvazia as listas |

```jsonc
// EventoReceptor
{ "tipo": "LOG",                    // LOG | ESPELHO | PING
  "momento": "2026-12-12T15:04:05Z",
  "resumo": "lote do http-logger com 5 registros",
  "logs": [ { "momento": "2026-12-12T15:04:05Z", "rota": "lab-whoami", "metodo": "GET", "uri": "/whoami/",
              "status": 200, "latenciaMs": 3.2, "latenciaUpstreamMs": 1.1, "requestId": "f7a1…", "consumer": null,
              "upstream": "172.20.0.5:80", "clienteIp": "172.20.0.9" } ],
  "espelho": null,                  // ESPELHO: { "metodo", "caminho", "cabecalhos", "corpo" }
  "chamada": { /* Chamada (alvo EVENTO) */ } }
```

---

## Console — `/v1/console` (módulo 11)

### `POST /v1/console` → `Resultado<RespostaConsole>`
Chamada livre à Admin API (`destino: ADMIN`, caminho começando em `/apisix/admin/`) ou pelo gateway
(`destino: GATEWAY`).
```jsonc
// request
{ "destino": "ADMIN", "metodo": "GET", "caminho": "/apisix/admin/routes", "cabecalhos": {}, "corpo": null }
// dados (corpo indentado e mascarado: credenciais dos consumers, client_secret, tokens)
{ "status": 200, "duracaoMs": 2.4, "cabecalhos": { "content-type": "application/json" }, "corpo": "{\n  \"key\": …" }
```

Leitura (`GET`) de qualquer caminho. Escrita (`PUT`, `PATCH`, `POST`, `DELETE`) na Admin API só em
`/apisix/admin/{tipo}/{id}`, com tipo entre `routes`, `services`, `upstreams`, `consumers`, `consumer_groups`,
`plugin_configs` e `global_rules`, e id começando com `lab-` ou `teste-`. Recusado com 400 e a alternativa na
mensagem:
- `POST` sem id (o APISIX gera um id aleatório, fora do padrão);
- ids fora de `lab-*`/`teste-*` (ex.: `routes/producao`);
- escrita em `ssls`, `secrets`, `protos`, `stream_routes`, `plugin_metadata` e `configs` (afetam o gateway inteiro);
- corpo que não é JSON válido.
