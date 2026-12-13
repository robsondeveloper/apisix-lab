# APISIX Lab

Laboratório didático para aprender **[Apache APISIX](https://apisix.apache.org/)** na prática: um sistema
web em que cada tela exercita um recurso do gateway e **mostra as chamadas exatas** feitas à Admin API, ao
gateway, à Control API, ao etcd, ao Valkey, ao Keycloak, ao OPA e ao exportador Prometheus, com o **comando
equivalente** (`curl`, `etcdctl`, `valkey-cli`), quem fez a chamada e quanto tempo levou.

| Camada | Tecnologia |
|---|---|
| API gateway | Apache APISIX 3.21.0 (`apache/apisix:3.21.0-debian`), modo `traditional` com etcd |
| Configuração | etcd v3.7.4 (`quay.io/coreos/etcd:v3.7.4`), com volume |
| Contadores de rate limit | Valkey 9.2.2 (`valkey/valkey:9.2.2-alpine`) |
| Identidade e autorização (coadjuvantes) | Keycloak 26.8.2 (`start-dev`) e OPA 1.23.2 (`openpolicyagent/opa:1.23.2-debug`) |
| Upstreams de exemplo | `traefik/whoami:v1.12.0` (v1 e v2) e `mccutchen/go-httpbin:2.26.0` |
| Backend | Java 25 + Quarkus 4.0.2 (Admin API, gateway, etcd, Keycloak e OPA pelo `HttpClient` do JDK, sem SDK; Valkey pelo `quarkus-redis-client`); receptor do `http-logger` e do `proxy-mirror` |
| Frontend | Angular 22 (standalone, signals, zoneless) servido por nginx |
| Infra | Docker Compose |

## O que é o Apache APISIX?

O APISIX é um **gateway de API** de código aberto (licença Apache 2.0), projeto de primeiro nível da Apache
Software Foundation. O plano de dados roda em NGINX/OpenResty (Lua). A configuração (rotas, upstreams,
consumers, plugins) fica no **etcd**, e cada mudança feita pela Admin API chega aos workers em
milissegundos, sem reload. Mais de cem plugins (109 nesta versão) cobrem autenticação, autorização, limites,
transformação, resiliência e observabilidade.

Por que APISIX e não Kong: a Kong parou de publicar builds open source do Gateway depois da 3.9. O APISIX
segue Apache 2.0, com releases frequentes. (Hoje não há uma linha LTS vigente: o lab fixa a 3.21.0, a
última 3.x estável.)

Este lab fecha a trilha de identidade e acesso juntando o que veio antes, agora **na borda**: o Keycloak
(keycloak-lab) emite os tokens que o gateway valida, o OPA (opa-lab) decide a autorização a cada requisição e
o Valkey guarda os contadores de rate limit compartilhados, o mesmo `INCR` + `EXPIRE` do valkey-lab, agora
feito por um plugin.

Ideias centrais que o laboratório explora:

- **Rota → serviço → upstream** → casar a requisição (uri, host, método, cabeçalhos) e mandar a um conjunto
  de nós balanceado.
- **Plugins por camada** → global rule, rota, serviço, consumer e plugin config, executados por fase
  (`rewrite`, `access`, `header_filter`, `log`) e prioridade.
- **Configuração dinâmica** → a Admin API grava no etcd e os workers observam (*watch*). Não há reload.
- **Consumers** → quem chama a API (key-auth, basic-auth, jwt-auth) e o que vale para ele.
- **Segurança na borda** → OIDC (Keycloak), autorização externa (OPA) e rate limit (Valkey), antes de o
  upstream gastar CPU.
- **Tráfego e resiliência** → canary, espelhamento, health checks, circuit breaker, timeouts e retries.

## Estrutura

```
apisix-lab/
├── apisix/config.yaml        # configuração comentada do APISIX (portas, etcd, admin key, Prometheus)
├── backend/                  # Quarkus 4 (Java 25)
│   └── src/main/resources/
│       └── opa/lab-gateway.rego   # a política da loja aplicada no gateway (enviada ao OPA no preparar)
├── frontend/                 # Angular 22
├── docs/API.md               # contrato da API REST do backend
├── e2e/                      # Playwright: critérios de aceite pela interface
├── docker-compose.yml
└── docker-compose.dev.yml    # override para rodar backend e frontend na máquina
```

## Como rodar

Pré-requisito: Docker com Compose (o lab usa cerca de 2 GB de RAM). Não é preciso ter Java, Maven ou Node
instalados: o build acontece dentro dos containers.

```bash
docker compose up -d --build
```

| Serviço | Endereço | Porta padrão evitada |
|---|---|---|
| Frontend | http://localhost:24600 | 4200 |
| Backend (API) | http://localhost:28480/v1 | 8080 |
| Swagger UI | http://localhost:28480/q/swagger-ui | — |
| Gateway (plano de dados) | http://localhost:39080/whoami/ | 9080 |
| Admin API (plano de controle) | http://localhost:39180/apisix/admin/routes (cabeçalho `X-API-KEY`) | 9180 |
| Dashboard embutido do APISIX | http://localhost:39180/ui/ | — |
| Métricas Prometheus | http://localhost:29091/apisix/prometheus/metrics | 9091 |
| Keycloak (console admin, `admin` / `admin`) | http://localhost:38401 | 8080 |

As portas são publicadas apenas em `127.0.0.1`, ou seja, só esta máquina acessa. Ficam só na rede interna:
etcd (2379), Control API do APISIX (9090), Valkey (6379), OPA (8181), whoami (80) e httpbin (8080).
Containers usam o prefixo `apisix-lab`. O único volume é `etcd-dados`: a configuração do gateway sobrevive a
`docker compose restart apisix` e a `down`/`up`.

**Exceção de healthcheck**: `traefik/whoami` e `go-httpbin` são imagens mínimas sem shell, então não há como
rodar um healthcheck dentro delas. Quem verifica os dois é o próprio APISIX (health check ativo, módulo 3).
APISIX e Keycloak não têm `curl`/`wget`: o healthcheck usa o `/dev/tcp` do bash; o do OPA usa o próprio
binário (`opa eval` com `http.send`).

### O que acontece na primeira subida

1. O **etcd** sobe com o volume; o **APISIX** espera ele ficar `healthy` e lê a configuração sob `/apisix`.
2. Valkey, OPA, Keycloak e os upstreams sobem em paralelo.
3. O **backend** espera a Admin API e o Keycloak e **prepara o lab** (idempotente; o botão **Preparar** da
   tela Início refaz): 28 passos com upstreams, rotas, global rule, plugin config e consumers no APISIX,
   o realm `lab` no Keycloak (que roda em `start-dev`, sem volume) e a política `lab-gateway` no OPA.
4. O **frontend** sobe quando o backend fica `healthy`.

Em cerca de 40 segundos a tela inicial mostra **ativo**. O OPA guarda políticas só em memória: se o
container dele for recriado, o badge fica **degradado** e o **Preparar** reenvia a política. O mesmo vale
para o realm do Keycloak.

Personas (realm `lab`, as mesmas do keycloak-lab) e consumers:

| Usuário | Senha | Papel | Pode |
|---|---|---|---|
| `ana` | `senha-ana-123` | gerente | lê, cria e apaga pedidos |
| `bruno` | `senha-bruno-123` | vendedor | lê e cria pedidos |
| `carla` | `senha-carla-123` | cliente | só lê |

| Consumer | Plugins | Credencial (APENAS PARA ESTUDO) |
|---|---|---|
| `lab-ana` | `key-auth`, `basic-auth` | `apikey: chave-da-ana`; `ana` / `senha-ana-123` |
| `lab-app` | `jwt-auth` | `key: lab-app-chave`, segredo HS256 `segredo-hs256-do-lab-app-so-para-estudo` |

### CLI: `curl`, `etcdctl`, `valkey-cli`

Qualquer comando do terminal da aplicação pode ser colado no terminal da máquina. A Admin API e o gateway
estão publicados:

```bash
export APISIX_ADMIN_KEY=lab-admin-key-estudo
curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/routes | jq '.list[].value.id'
curl -si http://localhost:39080/whoami/
curl -s http://localhost:29091/apisix/prometheus/metrics | grep apisix_http_status
```

etcd e Valkey têm a CLI no próprio container:

```bash
docker exec -it apisix-lab-etcd etcdctl get /apisix/routes --prefix --keys-only
docker exec -it apisix-lab-etcd etcdctl get /apisix/consumers/lab-ana --print-value-only   # credenciais como $ENC$v1$…
docker exec -it apisix-lab-valkey valkey-cli --scan --pattern 'plugin-limit-*'
```

A Control API e o OPA não estão publicados, e as imagens do APISIX e do OPA não têm `curl`: o terminal
mostra um `curlimages/curl` na rede do compose:

```bash
docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s http://apisix:9090/v1/healthcheck
docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s http://opa:8181/v1/policies/lab-gateway
```

### Parar

```bash
docker compose down        # para os containers; a configuração do APISIX fica no volume do etcd
docker compose down -v     # remove também o volume: a próxima subida recria tudo sozinha
```

O botão **Recriar do zero** da tela Início apaga os objetos `lab-*`/`teste-*` do APISIX, o realm e a política
do OPA e prepara tudo de novo, sem reiniciar nada.

## Roteiro de estudo

Cada tela tem um roteiro **Experimente**, uma seção **Conceito** com a teoria e o painel **Terminal** com
tudo o que o backend enviou à Admin API (`admin>`), ao gateway (`gw>`), à Control API (`ctl>`), ao etcd
(`etcd>`), ao Valkey (`valkey>`), ao Keycloak (`kc>`), ao OPA (`opa>`) e ao Prometheus (`prom>`), além do que
o APISIX mandou por conta própria ao backend (`sse>`: lotes do `http-logger` e cópias do `proxy-mirror`).

| # | Módulo | Recurso | Cenário | Operações principais |
|---|---|---|---|---|
| 1 | Início e visão geral | `/apisix/admin/plugins/list` | Versão, plugins, contagem de objetos, chaves do etcd, preparar e recriar | `GET /apisix/admin/plugins/list`, `GET /apisix/admin/routes`, Control API `/v1/healthcheck`, etcd `range /apisix/` |
| 2 | Rotas, serviços e upstreams | `/apisix/admin/routes` | Criar `lab-produtos`, trocar o `uri` sem reload, comparar com a chave do etcd, 404 do próprio APISIX | `PUT /apisix/admin/routes/{id}`, `PUT /apisix/admin/services/{id}`, etcd `range` |
| 3 | Balanceamento e health checks | `/apisix/admin/upstreams/lab-whoami` | Pesos, `chash` por IP ou cabeçalho, nó travado (`docker compose pause whoami-v2`) com e sem health check | `PATCH /apisix/admin/upstreams/lab-whoami`, Control API `/v1/healthcheck/upstreams/lab-whoami` |
| 4 | Plugins e transformação | `/plugins/*` → httpbin | Cabeçalho ao upstream e na resposta, cors, plugin config, global rule × rota, schema | `proxy-rewrite`, `response-rewrite`, `cors`, `plugin_configs`, `global_rules`, `GET /apisix/admin/plugins/{nome}` |
| 5 | Rate limiting | `/limites/*` → whoami | 5 por minuto com `local` e com `redis` (contador no Valkey), `limit-req` com burst, `limit-conn` | `limit-count`, `limit-req`, `limit-conn`, Valkey `SCAN`/`GET`/`TTL` |
| 6 | Autenticação | `/auth/*` → httpbin | key-auth, basic-auth, jwt-auth (HS256 assinado pelo backend), openid-connect com o Keycloak; token vencido; JWKS × introspecção | consumers, `openid-connect` (`bearer_only`), token endpoint do Keycloak |
| 7 | Autorização com OPA | `/opa/*` → httpbin `/anything/*` | A política da loja na borda: carla não apaga, ana apaga; trocar a regra sem tocar no APISIX | `openid-connect` + `opa` (`policy: lab/gateway`), `PUT /v1/policies/lab-gateway`, `POST /v1/data/lab/gateway` |
| 8 | Canary e tráfego | `/canary/*` → v1 | 90/10 por peso, regra por `X-Canary`, blue-green, espelho para o backend | `traffic-split`, `proxy-mirror` |
| 9 | Resiliência | `/resiliencia/*` → httpbin | Timeout de 1 s contra `/delay/3`, retries, circuit breaker contra `/status/500` | `timeout`, `retries`, `api-breaker` |
| 10 | Observabilidade | `/apisix/prometheus/metrics` | Status e latência por rota, logs em lote, `X-Request-Id` | `prometheus`, `http-logger`, `request-id` |
| 11 | Console | `/apisix/admin/*` · gateway | Chamada livre à Admin API ou pelo gateway, com bloqueios | qualquer caminho permitido |

Objetos criados pelo lab (todos com id `lab-*`):

| Objeto | Para quê |
|---|---|
| Upstreams `lab-whoami` (v1 + v2, timeout de conexão de 2 s), `lab-httpbin`, `lab-whoami-v1`, `lab-whoami-v2`, `lab-resiliencia` | Balanceamento, canary (v1/v2 separados para o `traffic-split`), resiliência (retries só nele) |
| Rotas fixas `lab-whoami` (`/whoami/*`) e `lab-httpbin` (`/httpbin/*`) | Ponto de entrada dos roteiros |
| Rotas editáveis `lab-plugins`, `lab-limites`, `lab-auth`, `lab-opa`, `lab-canary`, `lab-resiliencia` | Uma por módulo: cada tela mexe só na sua |
| Global rule `lab-observabilidade` (`prometheus`, `request-id`) | Métricas e correlação |
| Global rules `lab-plugins-global` e `lab-logs` (criadas pelas telas) | Global rule × rota (módulo 4) e `http-logger` (módulo 10) |
| Plugin config `lab-padrao` (`response-rewrite` + `cors`) | Reuso de plugins entre rotas |
| Consumers `lab-ana` (key-auth + basic-auth), `lab-app` (jwt-auth) | Autenticação por consumer |
| Realm `lab` no Keycloak: papéis `gerente`, `vendedor`, `cliente`; clients `lab-gateway` (confidencial, do plugin), `teste-ropc` e `teste-ropc-curto` (token de 5 s); usuários `ana`, `bruno`, `carla` | OIDC `bearer_only`, token vencido |
| Política OPA `lab-gateway` (pacote `lab.gateway`) | Autorização na borda |

Sugestões para observar:

- **Sem reload**: no módulo 2, troque o `uri` e teste na hora. A `mod_revision` do etcd sobe a cada gravação.
- **404 de quem?** Uma rota que não casa dá 404 **do APISIX** (sem `X-APISIX-Upstream-Status`); uma rota sem
  `proxy-rewrite` dá 404 **do upstream**. A tela mostra a diferença.
- **Nó travado × nó parado**: `docker compose stop whoami-v2` não derruba nada, porque o nome some do DNS do
  Docker e o APISIX tira o nó da lista. `docker compose pause` imita o caso difícil: sem health check, cada
  requisição que cai no v2 espera 5 s e volta como `504, 200` em `X-APISIX-Upstream-Status`; com o health check
  ativo, o v2 vira `unhealthy` em menos de 2 s.
- **O contador no Valkey**: com `policy: redis`, a chave é
  `plugin-limit-count:v1:/apisix/routes/lab-limites:<hash>:<ip>`, com TTL igual à janela.
- **Cache da introspecção**: na comparação do módulo 6, só a primeira requisição de cada token vai ao
  Keycloak; as seguintes saem do cache do plugin (até o `exp`), tão rápidas quanto o JWKS.
- **Credenciais cifradas**: `GET` na Admin API devolve as credenciais dos consumers decifradas; no etcd elas
  estão como `$ENC$v1$…` (`data_encryption`, ligado por padrão).
- **O disjuntor conta timeouts**: um 504 logo antes da rajada de 500 abre o circuito uma requisição mais cedo.
  O tempo de quebra começa em 2 s e dobra a cada nova abertura, até `max_breaker_sec`.
- **Rodízio é determinístico**: 50 requisições a 10% no canary dão exatamente 45 e 5, não "mais ou menos".

### Exercícios propostos

1. **Plugin serverless**: use `serverless-pre-function` com um trecho Lua que recusa requisições sem `X-Loja`.
2. **Consumer groups**: crie um grupo `lab-parceiros` com limite próprio e mova `lab-app` para ele (o console
   aceita escrita em `consumer_groups/lab-*`).
3. **Modo standalone**: suba um segundo APISIX com `config_provider: yaml` lendo um `apisix.yaml` e compare com
   o modo etcd.
4. **mTLS com o upstream**: gere certificados (o PKI do openbao-lab serve) e exija mTLS entre APISIX e `httpbin`.
5. **Proteção de borda**: `ip-restriction`, `uri-blocker` e `ua-restriction` contra uma lista de exemplo.
6. **Prévia do Kubernetes**: leia a documentação do APISIX Ingress Controller e do suporte à Gateway API e
   escreva o `HTTPRoute` equivalente à rota `lab-whoami`.

## Desenvolvimento local (sem Docker para as aplicações)

Suba só a infra. O override publica etcd, Valkey, OPA e a Control API no `127.0.0.1` e faz o nome `backend`,
que o APISIX usa para o `http-logger` e o `proxy-mirror`, apontar para a sua máquina:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d \
  etcd apisix valkey opa keycloak whoami-v1 whoami-v2 httpbin
```

O `openid-connect` busca o discovery do Keycloak **de dentro** do container, e o `iss` dos tokens precisa ser
o mesmo dos dois lados. Por isso, no modo dev, o backend também usa o nome `keycloak`: acrescente ao
`/etc/hosts` da máquina

```
127.0.0.1 keycloak
```

**Backend** (JDK 25):

```bash
cd backend
KEYCLOAK_URL=http://keycloak:38401 ./mvnw quarkus:dev
# http://localhost:28480 — Admin API em localhost:39180, etcd em localhost:22379, Valkey em localhost:46379,
# Control API em localhost:39090, OPA em localhost:38181
```

> O Quarkus 4.0.2 vem do Maven Central. Se o seu `~/.m2/settings.xml` redireciona tudo para um
> repositório corporativo que ainda não tem essa versão, o build local falha. Nesse caso, use o build
> via Docker (`docker compose build backend`).

**Testes** do backend (`@QuarkusTest` + RestAssured, sem mocks, contra o compose real: não há Dev Services
para o APISIX). O `http-logger` e o `proxy-mirror` mandam para `http://backend:28480`, então pare o backend
do compose e rode os testes na mesma rede, com esse alias:

```bash
docker compose up -d --build
docker compose stop backend
docker run --rm --name apisix-lab-testes --network apisix-lab_default --network-alias backend \
  -v "$PWD/backend:/src:ro" -v "$HOME/.m2:/root/.m2" \
  -e APISIX_ADMIN_URL=http://apisix:39180 -e APISIX_GATEWAY_URL=http://apisix:39080 \
  -e APISIX_CONTROL_URL=http://apisix:9090 -e APISIX_PROMETHEUS_URL=http://apisix:29091 \
  -e ETCD_URL=http://etcd:2379 -e QUARKUS_REDIS_HOSTS=redis://valkey:6379 \
  -e KEYCLOAK_URL=http://keycloak:38401 -e OPA_URL=http://opa:8181 \
  maven:3.9-eclipse-temurin-25 \
  sh -c 'mkdir -p /work && cp -r /src /work/b && cd /work/b && mvn -B test -Dquarkus.http.test-port=28480'
docker compose start backend
```

São 64 testes (cerca de 30 s). Mudanças na Admin API chegam aos workers de forma assíncrona: os testes que
passam pelo gateway fazem até 5 tentativas com 200 ms de intervalo. Os objetos criados pelos testes têm
prefixo `teste-` e são removidos; as rotas editáveis voltam ao padrão no fim de cada teste.

**Frontend** (Node 22.22+ ou 24.15+):

```bash
cd frontend
npm install
npm start                 # http://localhost:24601 — /v1 é encaminhado para localhost:28480
npm test                  # Vitest: formatos, terminal, lógica das telas e axe-core em todas as rotas
```

O `src/app/testes/respostas-api.ts` tem respostas reais do backend (tokens trocados por JWT sintéticos),
tipadas com `modelos.ts`: se um DTO mudar, o arquivo deixa de compilar. Para regravar, suba o lab e chame os
mesmos endpoints. A paleta de `src/styles/_tokens.scss` foi conferida com contraste ≥ 4,5:1 sobre todos os
fundos; o e2e confere de novo no navegador.

**E2E** (Playwright, no host, contra o lab no ar; um teste por critério de aceite e axe com contraste em
todas as telas). O teste do health check pausa e solta o `whoami-v2`, e o de persistência reinicia o APISIX:

```bash
cd e2e
npm install
npx playwright install chromium
npm test                  # ~1 min; npm run relatorio abre o relatório HTML
```

## Configuração do APISIX

O arquivo [`apisix/config.yaml`](apisix/config.yaml) é comentado bloco a bloco e montado em
`/usr/local/apisix/conf/config.yaml`. Destaques:

- `node_listen: 39080` e `admin_listen: 39180`: as mesmas portas dentro e fora do container.
- `enable_control` com `control.ip: 0.0.0.0`: a Control API (health checks, schemas) fica acessível na rede
  do compose (a imagem não tem `curl`; o healthcheck do compose usa `/dev/tcp`).
- `deployment.role: traditional` com `config_provider: etcd` e `prefix: /apisix`: o mesmo processo é plano de
  controle e de dados.
- `admin_key` **fixa** (`lab-admin-key-estudo`, role `admin`): vazia, a versão atual gera uma aleatória e o
  backend perderia o acesso.
- `allow_admin` com `127.0.0.0/8` e as faixas privadas: o padrão só libera `127.0.0.0/24`, e o backend chega
  por outro IP da rede do compose (receberia 403).
- `dns_resolver_valid: 5`: nós por nome são re-resolvidos a cada 5 s.
- `show_upstream_status_in_response_header: true`: o cabeçalho `X-APISIX-Upstream-Status` (`200`, ou
  `504, 200` quando houve retry) mostra se a resposta veio do upstream; sem ele, foi o próprio gateway.
- `worker_processes: 2`: mais de um worker, para o rate limit `local` mostrar o que significa "por instância".
- `plugin_attr.prometheus`: exportador numa porta própria (29091), fora do gateway, com `refresh_interval: 2`
  (padrão 15) para o módulo 10 responder quase na hora.
- A lista `plugins:` **não** é declarada: ela substituiria a padrão inteira.

Diferenças em relação à spec, verificadas na versão fixada:

| Spec | Lab | Por quê |
|---|---|---|
| etcd `v3.6.x` | `v3.7.4` | Última estável na data do lab |
| `go-httpbin:v2.x` | `2.26.0` | As tags da imagem não têm o `v` |
| CLI `docker exec apisix-lab-apisix curl` e `wget` no OPA | `curlimages/curl:8.17.0` na rede do compose | A imagem do APISIX não tem `curl`; o terminal mostra um comando que funciona |
| `match.vars [["http_x-canary", …]]` | `http_x_canary` | Variável do NGINX: hífen vira sublinhado |
| `chash` por `remote_addr` | também por cabeçalho `X-Cliente` | Com `hash_on: vars`, o schema não aceita `http_*`: o lab usa `hash_on: header`, `key: X-Cliente` |
| "com `local`, cada worker conta sozinho" | cada **instância** conta sozinha | O contador `local` fica num `lua_shared_dict`, compartilhado entre os workers |
| `docker compose stop whoami-v2` (módulo 3) | `docker compose pause` | Parado, o nome some do DNS e o APISIX tira o nó sem erro; pausado, o nó trava e o health check faz diferença |
| módulo 7 em `/httpbin/anything/pedidos/1` | rota própria `/opa/*` → httpbin `/anything/*` | Os plugins de OIDC e OPA ficam numa rota só deste módulo |
| `jwt-auth` com endpoint de assinatura | token HS256 assinado pelo backend | O plugin não tem mais endpoint de assinatura |
| clients `lab-gateway` e `teste-ropc` | + `teste-ropc-curto` (token de 5 s) e *audience mapper* nos dois ROPC | Token vencido sob demanda; o Keycloak 26 só introspecta tokens cujo `aud` inclui o client que pergunta |
| — | alvo de terminal `PROMETHEUS` | O exportador de métricas é um servidor à parte (29091) |

## Observações de segurança

Este é um ambiente de estudo e faz de propósito várias coisas que **nunca** se fazem em produção:

- **Admin key fixa** e conhecida, e `allow_admin` aberto para as redes privadas. Em produção: admin key forte
  vinda de um cofre (OpenBao), Admin API fora da rede pública, ou planos separados (`role: control_plane` e
  `data_plane`), com a Admin API desligada nos nós que recebem tráfego.
- **etcd sem autenticação e sem TLS**. Em produção: TLS mútuo e usuários com RBAC no etcd.
- **Keycloak em `start-dev`** (H2, admin `admin`/`admin`) e clients com **ROPC** (*direct access grants*), um
  atalho para obter tokens sem navegador. O certo é o fluxo de código (keycloak-lab), com ROPC desligado.
- **Credenciais fixas** de key-auth, basic-auth e jwt-auth, e o client secret do `lab-gateway`, todos no código.
- **OPA sem autenticação** e **Valkey sem senha** na rede interna. Em produção: ACL e TLS no Valkey,
  `--authentication=token` no OPA, que deve ficar perto do gateway (sidecar).
- **Tudo em HTTP**. Em produção: TLS no gateway (`ssls` ou cert-manager) e até os upstreams.
- `show_upstream_status_in_response_header` e o endpoint de métricas revelam detalhes internos: ficam
  desligado e restrito em produção. Revise os plugins habilitados (`serverless-*` desligado se não for usado).
- As portas só são publicadas em `127.0.0.1`: não exponha este compose na rede.
- O console da Admin API lê tudo, mas só escreve em rotas, serviços, upstreams, consumers, consumer groups,
  plugin configs e global rules com id `lab-*` ou `teste-*`, e recusa `ssls`, `secrets`, `plugin_metadata` e
  afins. No terminal e nas respostas, valores sensíveis (admin key, `apikey`, `Authorization`, senhas,
  `client_secret`, tokens) aparecem mascarados (`lab-••••`, `eyJh••••`).
