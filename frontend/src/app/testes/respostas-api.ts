// Respostas reais do backend, gravadas com o lab no ar (ver README, "Testes do frontend").
// Tipadas com modelos.ts: se um DTO mudar, este arquivo deixa de compilar. Tokens trocados por JWT sintéticos.
import { Balanceamento, Chamada, ChaveValkey, Comparacao, Credenciais, EstadoAutenticacao, EstadoCanary, EstadoLimites, EstadoOpa, EstadoPlugins, EstadoResiliencia, Json, Logger, Metricas, Preparacao, Rajada, Recebidos, Recursos, RespostaConsole, RespostaGateway, RotaGravada, Saude, Status, TesteOpa, TokenGerado } from '../core/api/modelos';

const getSistemaSaude: Saude = {
  "estado": "ATIVO",
  "versao": "3.21.0",
  "latenciaMs": 5.2,
  "detalhe": "APISIX e etcd no ar; objetos do lab presentes"
};

const getSistemaStatus: Status = {
  "apisix": {
    "versao": "3.21.0",
    "plugins": 109,
    "rotas": 9,
    "upstreams": 5,
    "servicos": 0,
    "consumers": 2,
    "globalRules": 1,
    "pluginConfigs": 1
  },
  "etcd": {
    "revisao": 47,
    "chaves": 31,
    "porTipo": {
      "consumers": 2,
      "global_rules": 1,
      "plugin_configs": 1,
      "routes": 9,
      "upstreams": 5
    }
  },
  "dependencias": [
    {
      "nome": "Control API",
      "disponivel": true,
      "detalhe": "porta 9090 (rede interna)"
    },
    {
      "nome": "Prometheus (exportador)",
      "disponivel": true,
      "detalhe": "porta 29091"
    },
    {
      "nome": "Keycloak",
      "disponivel": true,
      "detalhe": "realm lab"
    },
    {
      "nome": "OPA",
      "disponivel": true,
      "detalhe": "política lab-gateway carregada"
    },
    {
      "nome": "Valkey",
      "disponivel": true,
      "detalhe": "PING → PONG"
    }
  ],
  "eventosRecebidos": 0
};

const getSistemaCredenciais: Credenciais = {
  "enderecos": [
    {
      "nome": "Frontend do lab",
      "url": "http://localhost:24600"
    },
    {
      "nome": "Gateway (plano de dados)",
      "url": "http://localhost:39080"
    },
    {
      "nome": "Admin API (plano de controle)",
      "url": "http://localhost:39180/apisix/admin/routes"
    },
    {
      "nome": "APISIX Dashboard (embutido, pede a admin key)",
      "url": "http://localhost:39180/ui/"
    },
    {
      "nome": "Métricas Prometheus",
      "url": "http://localhost:29091/apisix/prometheus/metrics"
    },
    {
      "nome": "Console do Keycloak (admin / admin)",
      "url": "http://localhost:38401/admin/master/console/#/lab"
    },
    {
      "nome": "Swagger UI do backend",
      "url": "http://localhost:28480/q/swagger-ui"
    }
  ],
  "adminKey": "lab-admin-key-estudo",
  "personas": [
    {
      "usuario": "ana",
      "senha": "senha-ana-123",
      "papel": "gerente",
      "descricao": "lê, cria e apaga pedidos"
    },
    {
      "usuario": "bruno",
      "senha": "senha-bruno-123",
      "papel": "vendedor",
      "descricao": "lê e cria pedidos"
    },
    {
      "usuario": "carla",
      "senha": "senha-carla-123",
      "papel": "cliente",
      "descricao": "só lê"
    }
  ],
  "consumers": [
    {
      "username": "lab-ana",
      "plugins": [
        "key-auth",
        "basic-auth"
      ],
      "credencial": "apikey: chave-da-ana · basic: ana / senha-ana-123"
    },
    {
      "username": "lab-app",
      "plugins": [
        "jwt-auth"
      ],
      "credencial": "key: lab-app-chave · secret HS256: segredo-hs256-do-lab-app-so-para-estudo"
    }
  ],
  "comandos": [
    "export APISIX_ADMIN_KEY=lab-admin-key-estudo",
    "curl -s http://localhost:39180/apisix/admin/routes -H \"X-API-KEY: $APISIX_ADMIN_KEY\" | jq '.list[].value.id'",
    "curl -s http://localhost:39080/whoami/",
    "curl -s -H 'apikey: chave-da-ana' http://localhost:39080/auth/headers",
    "docker exec -it apisix-lab-etcd etcdctl get /apisix/routes/ --prefix --keys-only",
    "docker exec -it apisix-lab-valkey valkey-cli --scan --pattern 'plugin-limit-*'",
    "curl -sN http://localhost:28480/v1/receptor/eventos"
  ]
};

const postSistemaPreparar: Preparacao = {
  "passos": [
    {
      "descricao": "Upstream lab-whoami (whoami-v1:80 e whoami-v2:80, roundrobin)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Upstream lab-httpbin (httpbin:8080)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Upstream lab-whoami-v1 (só a v1)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Upstream lab-whoami-v2 (só a v2)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Upstream lab-resiliencia (httpbin, sem retries)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Global rule lab-observabilidade (prometheus + request-id)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Plugin config lab-padrao (response-rewrite + cors)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Consumer lab-ana (key-auth chave-da-ana + basic-auth ana)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Consumer lab-app (jwt-auth HS256, key lab-app-chave)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-whoami (/whoami/* → upstream lab-whoami)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-httpbin (/httpbin/* → upstream lab-httpbin)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-plugins (/plugins/* → httpbin)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-limites (/limites/* → whoami-v1, limit-count 5/min)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-auth (/auth/* → httpbin, key-auth)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-opa (/opa/* → httpbin, openid-connect + opa)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-canary (/canary/* → 90% v1, 10% v2)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Rota lab-resiliencia (/resiliencia/* → httpbin, timeout 1 s + api-breaker)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Realm lab no Keycloak (sslRequired none)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Papel gerente no realm lab",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Papel vendedor no realm lab",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Papel cliente no realm lab",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Client lab-gateway (confidencial: o APISIX o usa na introspecção)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Client teste-ropc (público, grant password, só para o lab)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Client teste-ropc-curto (tokens de 5 s)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Usuário ana (papel gerente)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Usuário bruno (papel vendedor)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Usuário carla (papel cliente)",
      "situacao": "JA_EXISTIA"
    },
    {
      "descricao": "Política lab-gateway no OPA (pacote lab.gateway)",
      "situacao": "JA_EXISTIA"
    }
  ]
};

const postGatewayRequisicao: RespostaGateway = {
  "metodo": "GET",
  "caminho": "/whoami/",
  "status": 200,
  "duracaoMs": 4.3,
  "cabecalhos": {
    "server": "APISIX/3.21.0",
    "x-apisix-upstream-status": "200",
    "x-request-id": "288493bb-2b5d-4a2f-b84a-eae4ba73d943",
    "content-type": "text/plain; charset=utf-8"
  },
  "corpo": "Name: v1\nHostname: f2c22bc05da9\nIP: 127.0.0.1\nIP: ::1\nIP: 172.18.0.6\nRemoteAddr: 172.18.0.9:32944\nGET / HTTP/1.1\r\nHost: apisix:39080\r\nUser-Agent: Java-http-client/25.0.5.1\r\nX-Forwarded-For: 172.18.0.10\r\nX-Forwarded-Host: apisix:39080\r\nX-Forwarded-Port: 39080\r\nX-Forwarded-Proto: http\r\nX-Real-Ip: 172.18.0.10\r\nX-Request-Id: 288493bb-2b5d-4a2f-b84a-eae4ba73d943\r\n\r\n",
  "servidor": "v1",
  "recusadaPeloGateway": false
};

const getRotas: Recursos = {
  "rotas": [
    {
      "id": "lab-auth",
      "uri": "/auth/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-httpbin",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "key-auth",
        "proxy-rewrite"
      ],
      "atualizadaEm": "2026-12-13T04:57:22Z"
    },
    {
      "id": "lab-canary",
      "uri": "/canary/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-whoami-v1",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "traffic-split"
      ],
      "atualizadaEm": "2026-12-13T04:56:08Z"
    },
    {
      "id": "lab-httpbin",
      "uri": "/httpbin/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-httpbin",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "proxy-rewrite"
      ],
      "atualizadaEm": "2026-12-13T04:53:13Z"
    },
    {
      "id": "lab-limites",
      "uri": "/limites/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-whoami-v1",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "limit-count"
      ],
      "atualizadaEm": "2026-12-13T04:56:08Z"
    },
    {
      "id": "lab-opa",
      "uri": "/opa/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-httpbin",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "opa",
        "openid-connect",
        "proxy-rewrite"
      ],
      "atualizadaEm": "2026-12-13T04:53:13Z"
    },
    {
      "id": "lab-plugins",
      "uri": "/plugins/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-httpbin",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "proxy-rewrite",
        "response-rewrite"
      ],
      "atualizadaEm": "2026-12-13T04:56:08Z"
    },
    {
      "id": "lab-produtos",
      "uri": "/produtos/*",
      "metodos": [
        "GET"
      ],
      "host": null,
      "upstreamId": "lab-httpbin",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [],
      "atualizadaEm": "2026-12-13T04:56:08Z"
    },
    {
      "id": "lab-resiliencia",
      "uri": "/resiliencia/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-resiliencia",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "api-breaker",
        "proxy-rewrite"
      ],
      "atualizadaEm": "2026-12-13T04:53:13Z"
    },
    {
      "id": "lab-whoami",
      "uri": "/whoami/*",
      "metodos": [],
      "host": null,
      "upstreamId": "lab-whoami",
      "servicoId": null,
      "pluginConfigId": null,
      "plugins": [
        "proxy-rewrite"
      ],
      "atualizadaEm": "2026-12-13T04:53:13Z"
    }
  ],
  "upstreams": [
    {
      "id": "lab-httpbin",
      "tipo": "roundrobin",
      "nos": {
        "httpbin:8080": 1
      }
    },
    {
      "id": "lab-resiliencia",
      "tipo": "roundrobin",
      "nos": {
        "httpbin:8080": 1
      }
    },
    {
      "id": "lab-whoami",
      "tipo": "roundrobin",
      "nos": {
        "whoami-v2:80": 1,
        "whoami-v1:80": 1
      }
    },
    {
      "id": "lab-whoami-v1",
      "tipo": "roundrobin",
      "nos": {
        "whoami-v1:80": 1
      }
    },
    {
      "id": "lab-whoami-v2",
      "tipo": "roundrobin",
      "nos": {
        "whoami-v2:80": 1
      }
    }
  ],
  "servicos": []
};

const putRotasLabProdutos: RotaGravada = {
  "id": "lab-produtos",
  "enviado": {
    "name": "lab-produtos",
    "desc": "criada pela tela Rotas do lab",
    "uri": "/produtos/*",
    "methods": [
      "GET"
    ],
    "upstream_id": "lab-httpbin"
  },
  "gravado": {
    "id": "lab-produtos",
    "update_time": 1797137843,
    "name": "lab-produtos",
    "uri": "/produtos/*",
    "methods": [
      "GET"
    ],
    "desc": "criada pela tela Rotas do lab",
    "upstream_id": "lab-httpbin",
    "create_time": 1797137768
  },
  "etcd": {
    "chave": "/apisix/routes/lab-produtos",
    "valor": {
      "desc": "criada pela tela Rotas do lab",
      "update_time": 1797137843,
      "id": "lab-produtos",
      "uri": "/produtos/*",
      "name": "lab-produtos",
      "methods": [
        "GET"
      ],
      "upstream_id": "lab-httpbin",
      "create_time": 1797137768
    },
    "createRevision": 39,
    "modRevision": 48,
    "versao": 2,
    "revisaoCluster": 48
  }
};

const getBalanceamento: Balanceamento = {
  "tipo": "roundrobin",
  "chave": null,
  "pesos": {
    "whoami-v2:80": 1,
    "whoami-v1:80": 1
  },
  "healthCheckAtivo": true,
  "healthCheckPassivo": false,
  "nos": []
};

const putBalanceamento: Balanceamento = {
  "tipo": "roundrobin",
  "chave": null,
  "pesos": {
    "whoami-v2:80": 1,
    "whoami-v1:80": 1
  },
  "healthCheckAtivo": true,
  "healthCheckPassivo": false,
  "nos": []
};

const getPlugins: EstadoPlugins = {
  "disponiveis": [
    "real-ip",
    "ai",
    "client-control",
    "proxy-buffering",
    "proxy-control",
    "request-id",
    "zipkin",
    "ext-plugin-pre-req",
    "fault-injection",
    "mocking",
    "serverless-pre-function",
    "cors",
    "ip-restriction",
    "ua-restriction",
    "referer-restriction",
    "csrf",
    "uri-blocker",
    "request-decompress",
    "request-validation",
    "chaitin-waf",
    "multi-auth",
    "openid-connect",
    "saml-auth",
    "cas-auth",
    "authz-casbin",
    "authz-casdoor",
    "wolf-rbac",
    "ldap-auth-advanced",
    "ldap-auth",
    "hmac-auth",
    "basic-auth",
    "jwt-auth",
    "jwe-decrypt",
    "key-auth",
    "dingtalk-auth",
    "feishu-auth",
    "acl",
    "consumer-restriction",
    "attach-consumer-label",
    "forward-auth",
    "opa",
    "authz-keycloak",
    "data-mask",
    "proxy-cache",
    "body-transformer",
    "ai-request-rewrite",
    "ai-prompt-guard",
    "ai-prompt-template",
    "ai-prompt-decorator",
    "ai-rag",
    "ai-proxy-multi",
    "ai-proxy",
    "ai-cache",
    "ai-aws-content-moderation",
    "ai-rate-limiting",
    "ai-aliyun-content-moderation",
    "ai-lakera-guard",
    "proxy-mirror",
    "graphql-proxy-cache",
    "proxy-rewrite",
    "workflow",
    "api-breaker",
    "graphql-limit-count",
    "limit-conn",
    "limit-count",
    "limit-req",
    "gzip",
    "traffic-label",
    "traffic-split",
    "redirect",
    "response-rewrite",
    "openapi-to-mcp",
    "oas-validator",
    "websocket-proxy",
    "degraphql",
    "kafka-proxy",
    "grpc-transcode",
    "grpc-web",
    "http-dubbo",
    "public-api",
    "prometheus",
    "datadog",
    "lago",
    "loki-logger",
    "elasticsearch-logger",
    "echo",
    "loggly",
    "http-logger",
    "splunk-hec-logging",
    "skywalking-logger",
    "google-cloud-logging",
    "sls-logger",
    "tcp-logger",
    "kafka-logger",
    "rocketmq-logger",
    "syslog",
    "udp-logger",
    "file-logger",
    "clickhouse-logger",
    "tencent-cloud-cls",
    "inspect",
    "example-plugin",
    "aws-lambda",
    "azure-functions",
    "openwhisk",
    "openfunction",
    "serverless-post-function",
    "ext-plugin-post-req",
    "ext-plugin-post-resp"
  ],
  "rota": {
    "response-rewrite": {
      "headers": {
        "set": {
          "X-Gateway": "rota"
        }
      }
    },
    "proxy-rewrite": {
      "regex_uri": [
        "^/plugins/(.*)",
        "/$1"
      ],
      "headers": {
        "set": {
          "X-Loja": "lab"
        }
      }
    }
  },
  "pluginConfigId": null,
  "pluginConfig": {
    "cors": {},
    "response-rewrite": {
      "headers": {
        "set": {
          "X-Plugin-Config": "lab-padrao"
        }
      }
    }
  },
  "globalRule": null
};

const putPluginsRota: EstadoPlugins = {
  "disponiveis": [
    "real-ip",
    "ai",
    "client-control",
    "proxy-buffering",
    "proxy-control",
    "request-id",
    "zipkin",
    "ext-plugin-pre-req",
    "fault-injection",
    "mocking",
    "serverless-pre-function",
    "cors",
    "ip-restriction",
    "ua-restriction",
    "referer-restriction",
    "csrf",
    "uri-blocker",
    "request-decompress",
    "request-validation",
    "chaitin-waf",
    "multi-auth",
    "openid-connect",
    "saml-auth",
    "cas-auth",
    "authz-casbin",
    "authz-casdoor",
    "wolf-rbac",
    "ldap-auth-advanced",
    "ldap-auth",
    "hmac-auth",
    "basic-auth",
    "jwt-auth",
    "jwe-decrypt",
    "key-auth",
    "dingtalk-auth",
    "feishu-auth",
    "acl",
    "consumer-restriction",
    "attach-consumer-label",
    "forward-auth",
    "opa",
    "authz-keycloak",
    "data-mask",
    "proxy-cache",
    "body-transformer",
    "ai-request-rewrite",
    "ai-prompt-guard",
    "ai-prompt-template",
    "ai-prompt-decorator",
    "ai-rag",
    "ai-proxy-multi",
    "ai-proxy",
    "ai-cache",
    "ai-aws-content-moderation",
    "ai-rate-limiting",
    "ai-aliyun-content-moderation",
    "ai-lakera-guard",
    "proxy-mirror",
    "graphql-proxy-cache",
    "proxy-rewrite",
    "workflow",
    "api-breaker",
    "graphql-limit-count",
    "limit-conn",
    "limit-count",
    "limit-req",
    "gzip",
    "traffic-label",
    "traffic-split",
    "redirect",
    "response-rewrite",
    "openapi-to-mcp",
    "oas-validator",
    "websocket-proxy",
    "degraphql",
    "kafka-proxy",
    "grpc-transcode",
    "grpc-web",
    "http-dubbo",
    "public-api",
    "prometheus",
    "datadog",
    "lago",
    "loki-logger",
    "elasticsearch-logger",
    "echo",
    "loggly",
    "http-logger",
    "splunk-hec-logging",
    "skywalking-logger",
    "google-cloud-logging",
    "sls-logger",
    "tcp-logger",
    "kafka-logger",
    "rocketmq-logger",
    "syslog",
    "udp-logger",
    "file-logger",
    "clickhouse-logger",
    "tencent-cloud-cls",
    "inspect",
    "example-plugin",
    "aws-lambda",
    "azure-functions",
    "openwhisk",
    "openfunction",
    "serverless-post-function",
    "ext-plugin-post-req",
    "ext-plugin-post-resp"
  ],
  "rota": {
    "response-rewrite": {
      "headers": {
        "set": {
          "X-Gateway": "rota"
        }
      }
    },
    "proxy-rewrite": {
      "regex_uri": [
        "^/plugins/(.*)",
        "/$1"
      ],
      "headers": {
        "set": {
          "X-Loja": "lab"
        }
      }
    }
  },
  "pluginConfigId": null,
  "pluginConfig": {
    "cors": {},
    "response-rewrite": {
      "headers": {
        "set": {
          "X-Plugin-Config": "lab-padrao"
        }
      }
    }
  },
  "globalRule": null
};

const getPluginsSchemaLimitCount: Json = {
  "if": {
    "properties": {
      "policy": {
        "enum": [
          "redis"
        ]
      }
    }
  },
  "encrypt_fields": [
    "redis_password",
    "sentinel_password"
  ],
  "oneOf": [
    {
      "required": [
        "count",
        "time_window"
      ]
    },
    {
      "required": [
        "rules"
      ]
    }
  ],
  "properties": {
    "sync_interval": {
      "type": "number",
      "default": -1
    },
    "allow_degradation": {
      "type": "boolean",
      "default": false
    },
    "window_type": {
      "type": "string",
      "default": "fixed",
      "enum": [
        "fixed",
        "sliding"
      ]
    },
    "rejected_code": {
      "type": "integer",
      "maximum": 599,
      "minimum": 200,
      "default": 503
    },
    "rejected_msg": {
      "type": "string",
      "minLength": 1
    },
    "policy": {
      "type": "string",
      "default": "local",
      "enum": [
        "local",
        "redis",
        "redis-cluster",
        "redis-sentinel"
      ]
    },
    "key": {
      "type": "string",
      "default": "remote_addr"
    },
    "_meta": {
      "type": "object",
      "additionalProperties": false,
      "properties": {
        "priority": {
          "type": "integer",
          "description": "priority of plugins by customized order"
        },
        "disable": {
          "type": "boolean"
        },
        "filter": {
          "type": "array",
          "description": "filter determines whether the plugin needs to be executed at runtime"
        },
        "error_response": {
          "oneOf": [
            {
              "type": "string"
            },
            {
              "type": "object"
            }
          ]
        },
        "pre_function": {
          "type": "string",
          "description": "function to be executed in each phase before execution of plugins. The pre_function will have access to two arguments: `conf` and `ctx`."
        }
      }
    },
    "rules": {
      "type": "array",
      "items": {
        "type": "object",
        "required": [
          "count",
          "time_window",
          "key"
        ],
        "properties": {
          "key": {
            "type": "string"
          },
          "time_window": {
            "oneOf": [
              {
                "type": "integer",
                "exclusiveMinimum": 0
              },
              {
                "type": "string"
              }
            ]
          },
          "count": {
            "oneOf": [
              {
                "type": "integer",
                "exclusiveMinimum": 0
              },
              {
                "type": "string"
              }
            ]
          },
          "header_prefix": {
            "type": "string",
            "description": "prefix for rate limit headers"
          }
        }
      }
    },
    "count": {
      "oneOf": [
        {
          "type": "integer",
          "exclusiveMinimum": 0
        },
        {
          "type": "string"
        }
      ]
    },
    "key_type": {
      "type": "string",
      "default": "var",
      "enum": [
        "var",
        "var_combination",
        "constant"
      ]
    },
    "time_window": {
      "oneOf": [
        {
          "type": "integer",
          "exclusiveMinimum": 0
        },
        {
          "type": "string"
        }
      ]
    },
    "show_limit_quota_header": {
      "type": "boolean",
      "default": true
    },
    "group": {
      "type": "string"
    }
  },
  "type": "object",
  "then": {
    "required": [
      "redis_host"
    ],
    "properties": {
      "redis_timeout": {
        "type": "integer",
        "minimum": 1,
        "default": 1000
      },
      "redis_ssl": {
        "type": "boolean",
        "default": false
      },
      "redis_ssl_verify": {
        "type": "boolean",
        "default": false
      },
      "redis_server_name": {
        "type": "string",
        "minLength": 1
      },
      "redis_keepalive_pool": {
        "type": "integer",
        "minimum": 1,
        "default": 100
      },
      "redis_keepalive_timeout": {
        "type": "integer",
        "minimum": 1000,
        "default": 10000
      },
      "redis_database": {
        "type": "integer",
        "minimum": 0,
        "default": 0
      },
      "redis_password": {
        "type": "string",
        "minLength": 0
      },
      "redis_username": {
        "type": "string",
        "minLength": 1
      },
      "redis_host": {
        "type": "string",
        "minLength": 2
      },
      "redis_port": {
        "type": "integer",
        "minimum": 1,
        "default": 6379
      }
    }
  },
  "else": {
    "then": {
      "required": [
        "redis_cluster_nodes",
        "redis_cluster_name"
      ],
      "properties": {
        "redis_timeout": {
          "type": "integer",
          "minimum": 1,
          "default": 1000
        },
        "redis_keepalive_timeout": {
          "type": "integer",
          "minimum": 1000,
          "default": 10000
        },
        "redis_cluster_ssl_verify": {
          "type": "boolean",
          "default": false
        },
        "redis_password": {
          "type": "string",
          "minLength": 0
        },
        "redis_keepalive_pool": {
          "type": "integer",
          "minimum": 1,
          "default": 100
        },
        "redis_cluster_nodes": {
          "type": "array",
          "minItems": 1,
          "items": {
            "type": "string",
            "maxLength": 100,
            "minLength": 2
          }
        },
        "redis_cluster_name": {
          "type": "string"
        },
        "redis_cluster_ssl": {
          "type": "boolean",
          "default": false
        }
      }
    },
    "else": {
      "if": {
        "properties": {
          "policy": {
            "enum": [
              "redis-sentinel"
            ]
          }
        }
      },
      "then": {
        "properties": {
          "redis_sentinels": {
            "type": "array",
            "minItems": 1,
            "items": {
              "type": "object",
              "required": [
                "host",
                "port"
              ],
              "additionalProperties": false,
              "properties": {
                "host": {
                  "type": "string",
                  "minLength": 2
                },
                "port": {
                  "type": "integer",
                  "maximum": 65535,
                  "minimum": 1
                }
              }
            }
          },
          "redis_master_name": {
            "type": "string",
            "minLength": 1
          },
          "redis_role": {
            "type": "string",
            "default": "master",
            "enum": [
              "master",
              "slave"
            ]
          },
          "redis_connect_timeout": {
            "type": "integer",
            "minimum": 1,
            "default": 1000
          },
          "redis_read_timeout": {
            "type": "integer",
            "minimum": 1,
            "default": 1000
          },
          "redis_keepalive_timeout": {
            "type": "integer",
            "minimum": 1,
            "default": 60000
          },
          "redis_database": {
            "type": "integer",
            "minimum": 0,
            "default": 0
          },
          "redis_username": {
            "type": "string",
            "minLength": 1
          },
          "sentinel_username": {
            "type": "string",
            "minLength": 1
          },
          "redis_password": {
            "type": "string",
            "minLength": 0
          },
          "sentinel_password": {
            "type": "string",
            "minLength": 0
          }
        },
        "required": [
          "redis_sentinels",
          "redis_master_name"
        ]
      }
    },
    "if": {
      "properties": {
        "policy": {
          "enum": [
            "redis-cluster"
          ]
        }
      }
    }
  },
  "$comment": "this is a mark for our injected plugin schema"
};

const getCanary: EstadoCanary = {
  "modo": "peso",
  "pesoV2": 10,
  "upstreamAtivo": "v1",
  "espelho": false,
  "rota": {
    "traffic-split": {
      "rules": [
        {
          "weighted_upstreams": [
            {
              "upstream_id": "lab-whoami-v2",
              "weight": 10
            },
            {
              "weight": 90
            }
          ]
        }
      ]
    }
  }
};

const putCanary: EstadoCanary = {
  "modo": "peso",
  "pesoV2": 10,
  "upstreamAtivo": "v1",
  "espelho": false,
  "rota": {
    "traffic-split": {
      "rules": [
        {
          "weighted_upstreams": [
            {
              "upstream_id": "lab-whoami-v2",
              "weight": 10
            },
            {
              "weight": 90
            }
          ]
        }
      ]
    }
  }
};

const getLimites: EstadoLimites = {
  "plugin": "limit-count",
  "configuracao": {
    "redis_timeout": 1000,
    "rejected_code": 429,
    "policy": "redis",
    "key": "remote_addr",
    "show_limit_quota_header": true,
    "count": 5,
    "time_window": 60,
    "key_type": "var",
    "redis_host": "valkey",
    "redis_port": 6379
  }
};

const putLimites: EstadoLimites = {
  "plugin": "limit-count",
  "configuracao": {
    "redis_timeout": 1000,
    "rejected_code": 429,
    "policy": "redis",
    "key": "remote_addr",
    "show_limit_quota_header": true,
    "count": 5,
    "time_window": 60,
    "key_type": "var",
    "redis_host": "valkey",
    "redis_port": 6379
  }
};

const postGatewayRajada: Rajada = {
  "total": 8,
  "duracaoMs": 12.0,
  "porStatus": {
    "200": 5,
    "429": 3
  },
  "porServidor": {
    "v1": 5
  },
  "respostas": [
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 200,
      "duracaoMs": 3.1,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-apisix-upstream-status": "200",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "4",
        "x-ratelimit-reset": "60",
        "x-request-id": "672d99fd-cf75-476d-8fec-f576b0cdaacb",
        "content-type": "text/plain; charset=utf-8"
      },
      "corpo": "Name: v1\nHostname: f2c22bc05da9\nIP: 127.0.0.1\nIP: ::1\nIP: 172.18.0.6\nRemoteAddr: 172.18.0.9:32944\nGET /limites/ HTTP/1.1\r\nHost: apisix:39080\r\nUser-Agent: Java-http-client/25.0.5.1\r\nX-Forwarded-For: 172.18.0.10\r\nX-Forwarded-Host: apisix:39080\r\nX-Forwarded-Port: 39080\r\nX-Forwarded-Proto: http\r\nX-Real-Ip: 172.18.0.10\r\nX-Request-Id: 672d99fd-cf75-476d-8fec-f576b0cdaacb\r\n\r\n",
      "servidor": "v1",
      "recusadaPeloGateway": false
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 200,
      "duracaoMs": 1.3,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-apisix-upstream-status": "200",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "3",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "74327ada-8219-42ee-98f8-ea2746306879",
        "content-type": "text/plain; charset=utf-8"
      },
      "corpo": "Name: v1\nHostname: f2c22bc05da9\nIP: 127.0.0.1\nIP: ::1\nIP: 172.18.0.6\nRemoteAddr: 172.18.0.9:32944\nGET /limites/ HTTP/1.1\r\nHost: apisix:39080\r\nUser-Agent: Java-http-client/25.0.5.1\r\nX-Forwarded-For: 172.18.0.10\r\nX-Forwarded-Host: apisix:39080\r\nX-Forwarded-Port: 39080\r\nX-Forwarded-Proto: http\r\nX-Real-Ip: 172.18.0.10\r\nX-Request-Id: 74327ada-8219-42ee-98f8-ea2746306879\r\n\r\n",
      "servidor": "v1",
      "recusadaPeloGateway": false
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 200,
      "duracaoMs": 0.9,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-apisix-upstream-status": "200",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "2",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "6ba12b4e-cbc7-4994-8979-f9687452d7be",
        "content-type": "text/plain; charset=utf-8"
      },
      "corpo": "Name: v1\nHostname: f2c22bc05da9\nIP: 127.0.0.1\nIP: ::1\nIP: 172.18.0.6\nRemoteAddr: 172.18.0.9:32944\nGET /limites/ HTTP/1.1\r\nHost: apisix:39080\r\nUser-Agent: Java-http-client/25.0.5.1\r\nX-Forwarded-For: 172.18.0.10\r\nX-Forwarded-Host: apisix:39080\r\nX-Forwarded-Port: 39080\r\nX-Forwarded-Proto: http\r\nX-Real-Ip: 172.18.0.10\r\nX-Request-Id: 6ba12b4e-cbc7-4994-8979-f9687452d7be\r\n\r\n",
      "servidor": "v1",
      "recusadaPeloGateway": false
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 200,
      "duracaoMs": 1.6,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-apisix-upstream-status": "200",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "1",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "9abf9fc3-4185-4606-b098-afbd8b51b024",
        "content-type": "text/plain; charset=utf-8"
      },
      "corpo": "Name: v1\nHostname: f2c22bc05da9\nIP: 127.0.0.1\nIP: ::1\nIP: 172.18.0.6\nRemoteAddr: 172.18.0.9:32944\nGET /limites/ HTTP/1.1\r\nHost: apisix:39080\r\nUser-Agent: Java-http-client/25.0.5.1\r\nX-Forwarded-For: 172.18.0.10\r\nX-Forwarded-Host: apisix:39080\r\nX-Forwarded-Port: 39080\r\nX-Forwarded-Proto: http\r\nX-Real-Ip: 172.18.0.10\r\nX-Request-Id: 9abf9fc3-4185-4606-b098-afbd8b51b024\r\n\r\n",
      "servidor": "v1",
      "recusadaPeloGateway": false
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 200,
      "duracaoMs": 1.4,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-apisix-upstream-status": "200",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "0",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "4f622805-a10f-427d-a12e-a78feae36c62",
        "content-type": "text/plain; charset=utf-8"
      },
      "corpo": "Name: v1\nHostname: f2c22bc05da9\nIP: 127.0.0.1\nIP: ::1\nIP: 172.18.0.6\nRemoteAddr: 172.18.0.9:32944\nGET /limites/ HTTP/1.1\r\nHost: apisix:39080\r\nUser-Agent: Java-http-client/25.0.5.1\r\nX-Forwarded-For: 172.18.0.10\r\nX-Forwarded-Host: apisix:39080\r\nX-Forwarded-Port: 39080\r\nX-Forwarded-Proto: http\r\nX-Real-Ip: 172.18.0.10\r\nX-Request-Id: 4f622805-a10f-427d-a12e-a78feae36c62\r\n\r\n",
      "servidor": "v1",
      "recusadaPeloGateway": false
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 429,
      "duracaoMs": 0.7,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "0",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "756110f9-0f76-4181-9577-9815cb728ce7",
        "content-type": "text/html; charset=utf-8"
      },
      "corpo": "<html>\r\n<head><title>429 Too Many Requests</title></head>\r\n<body>\r\n<center><h1>429 Too Many Requests</h1></center>\r\n<hr><center>openresty</center>\r\n<p><em>Powered by <a href=\"https://apisix.apache.org/\">APISIX</a>.</em></p></body>\r\n</html>\r\n",
      "servidor": null,
      "recusadaPeloGateway": true
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 429,
      "duracaoMs": 0.7,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "0",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "3d2b2037-181f-4545-8297-d330a1f1fe3b",
        "content-type": "text/html; charset=utf-8"
      },
      "corpo": "<html>\r\n<head><title>429 Too Many Requests</title></head>\r\n<body>\r\n<center><h1>429 Too Many Requests</h1></center>\r\n<hr><center>openresty</center>\r\n<p><em>Powered by <a href=\"https://apisix.apache.org/\">APISIX</a>.</em></p></body>\r\n</html>\r\n",
      "servidor": null,
      "recusadaPeloGateway": true
    },
    {
      "metodo": "GET",
      "caminho": "/limites/",
      "status": 429,
      "duracaoMs": 0.7,
      "cabecalhos": {
        "server": "APISIX/3.21.0",
        "x-ratelimit-limit": "5",
        "x-ratelimit-remaining": "0",
        "x-ratelimit-reset": "59.99",
        "x-request-id": "6ffb5773-615c-4397-a774-1d681b399873",
        "content-type": "text/html; charset=utf-8"
      },
      "corpo": "<html>\r\n<head><title>429 Too Many Requests</title></head>\r\n<body>\r\n<center><h1>429 Too Many Requests</h1></center>\r\n<hr><center>openresty</center>\r\n<p><em>Powered by <a href=\"https://apisix.apache.org/\">APISIX</a>.</em></p></body>\r\n</html>\r\n",
      "servidor": null,
      "recusadaPeloGateway": true
    }
  ]
};

const getLimitesValkey: ChaveValkey[] = [
  {
    "chave": "plugin-limit-count:v1:/apisix/routes/lab-limites:3178626163:172.18.0.10",
    "tipo": "string",
    "valor": "8",
    "ttlSegundos": 60
  }
];

const getAutenticacao: EstadoAutenticacao = {
  "modo": "key-auth",
  "validacao": null,
  "esconderCredencial": true,
  "rota": {
    "key-auth": {
      "hide_credentials": true
    },
    "proxy-rewrite": {
      "regex_uri": [
        "^/auth/(.*)",
        "/$1"
      ]
    }
  },
  "consumers": [
    {
      "username": "lab-ana",
      "plugins": [
        "basic-auth",
        "key-auth"
      ]
    },
    {
      "username": "lab-app",
      "plugins": [
        "jwt-auth"
      ]
    }
  ]
};

const postAutenticacaoJwt: TokenGerado = {
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJzaW50ZXRpY28ifQ.assinatura-sintetica-de-teste",
  "cabecalho": {
    "alg": "HS256",
    "typ": "JWT"
  },
  "payload": {
    "key": "lab-app-chave",
    "sub": "lab-app",
    "iat": 1797137843,
    "exp": 1797138143
  }
};

const postAutenticacaoKeycloakToken: TokenGerado = {
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJzaW50ZXRpY28ifQ.assinatura-sintetica-de-teste",
  "cabecalho": {
    "alg": "RS256",
    "typ": "JWT",
    "kid": "qRKXnSyUXnVcJst5tkeBrDbprYtv8wcq38X94B6RHEs"
  },
  "payload": {
    "exp": 1797138143,
    "iat": 1797137843,
    "jti": "onrtro:e6a5adc3-45fa-d31a-fbbd-b4abe638e92f",
    "iss": "http://keycloak:38401/realms/lab",
    "aud": [
      "lab-gateway",
      "account"
    ],
    "sub": "476cba7d-2254-4434-9f5a-4fda847bc3f2",
    "typ": "Bearer",
    "azp": "teste-ropc",
    "sid": "dfa8Hca9NbTLfkdKQjZJFCBr",
    "acr": "1",
    "realm_access": {
      "roles": [
        "offline_access",
        "default-roles-lab",
        "uma_authorization",
        "gerente"
      ]
    },
    "resource_access": {
      "account": {
        "roles": [
          "manage-account",
          "manage-account-links",
          "view-profile"
        ]
      }
    },
    "scope": "openid profile email",
    "email_verified": true,
    "name": "Ana Lab",
    "preferred_username": "ana",
    "given_name": "Ana",
    "family_name": "Lab",
    "email": "ana@lab.local"
  }
};

const postAutenticacaoComparar: Comparacao = {
  "jwks": {
    "primeiraMs": 2.0,
    "seguintesMs": 1.3,
    "status": {
      "200": 20
    }
  },
  "introspeccao": {
    "primeiraMs": 4.3,
    "seguintesMs": 0.9,
    "status": {
      "200": 20
    }
  }
};

const getOpa: EstadoOpa = {
  "politica": "# Política da loja aplicada NO GATEWAY (a mesma ideia do opa-lab, agora na borda).\n#\n# O plugin \"opa\" do APISIX envia, a cada requisição da rota lab-opa:\n#   input.type            \"http\"\n#   input.request         method, path, headers (em minúsculas), query, host, scheme, port\n#   input.var             remote_addr, server_port, timestamp...\n#   input.route           a rota inteira (with_route: true)\n# e espera um objeto com \"allow\" (obrigatório), \"reason\", \"status_code\" e \"headers\".\n#\n# O token já chega validado: o plugin openid-connect (prioridade 2599) roda ANTES do opa (2001)\n# e recusa assinatura, emissor ou validade inválidos. Aqui só lemos os papéis do payload.\npackage lab.gateway\n\nimport rego.v1\n\ndefault allow := false\n\n# Quem pode fazer o quê (papéis do realm \"lab\" no Keycloak)\npermitidos := {\n\t\"cliente\": {\"GET\"},\n\t\"vendedor\": {\"GET\", \"POST\"},\n\t\"gerente\": {\"GET\", \"POST\", \"PUT\", \"DELETE\"},\n}\n\ntoken := substring(input.request.headers.authorization, 7, -1) if {\n\tstartswith(input.request.headers.authorization, \"Bearer \")\n}\n\nclaims := io.jwt.decode(token)[1]\n\nusuario := object.get(claims, \"preferred_username\", \"anônimo\")\n\npapeis := {p | some p in object.get(object.get(claims, \"realm_access\", {}), \"roles\", []); permitidos[p]}\n\nmetodo := input.request.method\n\n# \"/opa/pedidos/1\" → [\"opa\", \"pedidos\", \"1\"]: o recurso é o segundo pedaço\npartes := [p | some p in split(input.request.path, \"/\"); p != \"\"]\n\ndefault recurso := \"/\"\n\nrecurso := partes[1] if count(partes) > 1\n\nallow if {\n\tsome papel in papeis\n\tmetodo in permitidos[papel]\n}\n\n# Quando nega, o APISIX devolve status_code (403) com \"reason\" no corpo e \"headers\" na resposta\nreason := sprintf(\"%s (%s) não pode %s em %s: só %s\", [\n\tusuario,\n\tconcat(\", \", papeis),\n\tmetodo,\n\trecurso,\n\tconcat(\", \", sort([m | some papel in papeis; some m in permitidos[papel]])),\n]) if {\n\tnot allow\n\tcount(papeis) > 0\n}\n\nreason := sprintf(\"%s não tem papel da loja (cliente, vendedor ou gerente)\", [usuario]) if {\n\tnot allow\n\tcount(papeis) == 0\n}\n\nstatus_code := 403 if not allow\n\n# Quando permite, estes cabeçalhos vão ao upstream (send_headers_upstream no plugin)\nheaders := {\n\t\"X-Usuario\": usuario,\n\t\"X-Papeis\": concat(\",\", papeis),\n}\n",
  "rota": {
    "opa": {
      "with_route": true,
      "send_headers_upstream": [
        "X-Usuario",
        "X-Papeis"
      ],
      "host": "http://opa:8181",
      "policy": "lab/gateway"
    },
    "proxy-rewrite": {
      "regex_uri": [
        "^/opa/(.*)",
        "/anything/$1"
      ]
    },
    "openid-connect": {
      "bearer_only": true,
      "use_jwks": true,
      "client_secret": "segr••••",
      "discovery": "http://keycloak:38401/realms/lab/.well-known/openid-configuration",
      "token_signing_alg_values_expected": "RS256",
      "client_id": "lab-gateway",
      "realm": "lab",
      "iat_slack": 0,
      "set_access_token_header": false,
      "access_token_expires_leeway": 0,
      "set_userinfo_header": true
    }
  }
};

const postOpaTestar: TesteOpa = {
  "input": {
    "type": "http",
    "request": {
      "scheme": "http",
      "method": "DELETE",
      "path": "/opa/pedidos/1",
      "host": "apisix",
      "port": 39080,
      "query": {},
      "headers": {
        "authorization": "Bearer eyJh••••",
        "host": "apisix:39080"
      }
    },
    "var": {
      "timestamp": 1797137844,
      "server_port": "39080"
    },
    "route": {
      "id": "lab-opa",
      "uri": "/opa/*"
    }
  },
  "decisao": {
    "allow": false,
    "reason": "carla (cliente) não pode DELETE em pedidos: só GET",
    "status_code": 403,
    "headers": {
      "X-Papeis": "cliente",
      "X-Usuario": "carla"
    }
  },
  "gateway": {
    "metodo": "DELETE",
    "caminho": "/opa/pedidos/1",
    "status": 403,
    "duracaoMs": 2.7,
    "cabecalhos": {
      "server": "APISIX/3.21.0",
      "x-request-id": "326dd422-aed9-4a46-987f-27f7a38a27c7",
      "content-type": "text/plain; charset=utf-8",
      "x-papeis": "cliente",
      "x-usuario": "carla"
    },
    "corpo": "carla (cliente) não pode DELETE em pedidos: só GET",
    "servidor": null,
    "recusadaPeloGateway": true
  }
};

const getResiliencia: EstadoResiliencia = {
  "timeoutSegundos": 1,
  "retries": 0,
  "disjuntor": true,
  "falhas": 3,
  "maxDisjuntorSegundos": 10,
  "codigoDisjuntor": 503,
  "rota": {
    "api-breaker": {
      "break_response_code": 503,
      "break_response_body": "{\"mensagem\":\"circuito aberto: o upstream falhou demais, tente mais tarde\"}",
      "break_response_headers": [
        {
          "key": "Content-Type",
          "value": "application/json"
        }
      ],
      "max_breaker_sec": 10,
      "healthy": {
        "successes": 1,
        "http_statuses": [
          200
        ]
      },
      "unhealthy": {
        "failures": 3,
        "http_statuses": [
          500,
          502,
          503,
          504
        ]
      }
    },
    "proxy-rewrite": {
      "regex_uri": [
        "^/resiliencia/(.*)",
        "/$1"
      ]
    }
  },
  "upstream": {
    "id": "lab-resiliencia",
    "desc": "módulo 9: httpbin com retries",
    "update_time": 1797137593,
    "retry_timeout": 0,
    "name": "lab-resiliencia",
    "type": "roundrobin",
    "nodes": {
      "httpbin:8080": 1
    },
    "retries": 0,
    "create_time": 1797137593
  }
};

const getMetricasLogger: Logger = {
  "ativo": false,
  "lote": 5,
  "esperaSegundos": 3
};

const getMetricas: Metricas = {
  "status": [
    {
      "rota": "lab-auth",
      "rotulo": "200",
      "valor": 111.0
    },
    {
      "rota": "lab-limites",
      "rotulo": "200",
      "valor": 5.0
    },
    {
      "rota": "lab-limites",
      "rotulo": "429",
      "valor": 3.0
    },
    {
      "rota": "lab-opa",
      "rotulo": "403",
      "valor": 2.0
    },
    {
      "rota": "lab-whoami",
      "rotulo": "200",
      "valor": 1.0
    }
  ],
  "latencia": [
    {
      "rota": "lab-auth",
      "rotulo": "apisix",
      "valor": 1.23
    },
    {
      "rota": "lab-auth",
      "rotulo": "request",
      "valor": 1.95
    },
    {
      "rota": "lab-auth",
      "rotulo": "upstream",
      "valor": 0.84
    },
    {
      "rota": "lab-limites",
      "rotulo": "apisix",
      "valor": 0.87
    },
    {
      "rota": "lab-limites",
      "rotulo": "request",
      "valor": 1.37
    },
    {
      "rota": "lab-limites",
      "rotulo": "upstream",
      "valor": 0.8
    },
    {
      "rota": "lab-opa",
      "rotulo": "apisix",
      "valor": 16.5
    },
    {
      "rota": "lab-opa",
      "rotulo": "request",
      "valor": 16.5
    },
    {
      "rota": "lab-whoami",
      "rotulo": "apisix",
      "valor": 1.0
    },
    {
      "rota": "lab-whoami",
      "rotulo": "request",
      "valor": 3.0
    },
    {
      "rota": "lab-whoami",
      "rotulo": "upstream",
      "valor": 2.0
    }
  ],
  "banda": [
    {
      "rota": "lab-auth",
      "rotulo": "egress",
      "valor": 345303.0
    },
    {
      "rota": "lab-auth",
      "rotulo": "ingress",
      "valor": 158811.0
    },
    {
      "rota": "lab-limites",
      "rotulo": "egress",
      "valor": 5100.0
    },
    {
      "rota": "lab-limites",
      "rotulo": "ingress",
      "valor": 832.0
    },
    {
      "rota": "lab-opa",
      "rotulo": "egress",
      "valor": 662.0
    },
    {
      "rota": "lab-opa",
      "rotulo": "ingress",
      "valor": 2892.0
    },
    {
      "rota": "lab-whoami",
      "rotulo": "egress",
      "valor": 611.0
    },
    {
      "rota": "lab-whoami",
      "rotulo": "ingress",
      "valor": 103.0
    }
  ],
  "etcdAlcancavel": true,
  "conexoes": {
    "accepted": 75.0,
    "active": 7.0,
    "handled": 75.0,
    "reading": 0.0,
    "waiting": 4.0,
    "writing": 3.0
  },
  "linhas": 349,
  "texto": "# HELP apisix_bandwidth Total bandwidth in bytes consumed per service in APISIX\n# TYPE apisix_bandwidth counter\napisix_bandwidth{type=\"egress\",route=\"lab-auth\",service=\"\",consumer=\"\",node=\"172.18.0.8\",request_type=\"traditional_http\",request_llm_model=\"\",llm_model=\"\"} 345303\napisix_bandwidth{type=\"egress\",route=\"lab-limites\",service=\"\",consumer=\"\",node=\"\",request_type=\"traditional_http\",request_llm_model=\"\",llm_model=\"\"} 1638\napisix_bandwidth{type=\"egress\",route=\"lab-limites\",service=\"\",consumer=\"\",node=\"172.18.0.6\",request_type=\"traditional_http\",request_llm_model=\"\",llm_model=\"\"} 3462\napisix_"
};

const getReceptor: Recebidos = {
  "logs": [],
  "espelhos": [],
  "totalLogs": 0,
  "totalEspelhos": 0
};

const postConsole: RespostaConsole = {
  "status": 200,
  "duracaoMs": 1.4,
  "cabecalhos": {
    "access-control-allow-origin": "*",
    "date": "Sun, 13 Dec 2026 04:57:24 GMT",
    "server": "APISIX/3.21.0",
    "access-control-allow-credentials": "true",
    "access-control-max-age": "3600",
    "transfer-encoding": "chunked",
    "x-api-version": "v3",
    "connection": "keep-alive",
    "content-type": "application/json",
    "access-control-expose-headers": "*"
  },
  "corpo": "{\n  \"key\" : \"/apisix/routes/lab-whoami\",\n  \"createdIndex\" : 24,\n  \"modifiedIndex\" : 24,\n  \"value\" : {\n    \"plugins\" : {\n      \"proxy-rewrite\" : {\n        \"regex_uri\" : [ \"^/whoami/(.*)\", \"/$1\" ]\n      }\n    },\n    \"update_time\" : 1797137593,\n    \"uri\" : \"/whoami/*\",\n    \"name\" : \"lab-whoami\",\n    \"id\" : \"lab-whoami\",\n    \"desc\" : \"módulos 1 e 3: /whoami/ → whoami v1 e v2\",\n    \"upstream_id\" : \"lab-whoami\",\n    \"create_time\" : 1797137593\n  }\n}"
};

export const CHAMADA_EXEMPLO: Chamada = {
  "alvo": "APISIX_ADMIN",
  "cli": "curl -s http://localhost:39180/apisix/admin/routes/lab-whoami -H \"X-API-KEY: $APISIX_ADMIN_KEY\"",
  "metodo": "GET",
  "caminho": "/apisix/admin/routes/lab-whoami",
  "status": 200,
  "duracaoMs": 4.5,
  "identidade": "admin key (role admin)",
  "cabecalhos": [
    "X-API-KEY: lab-••••"
  ],
  "corpo": null,
  "resposta": "{\"key\":\"/apisix/routes/lab-whoami\",\"createdIndex\":24,\"modifiedIndex\":24,\"value\":{\"plugins\":{\"proxy-rewrite\":{\"regex_uri\":[\"^/whoami/(.*)\",\"/$1\"]}},\"update_time\":1797137593,\"uri\":\"/whoami/*\",\"name\":\"lab-whoami\",\"id\":\"lab-whoami\",\"desc\":\"módulos 1 e 3: /whoami/ → whoami v1 e v2\",\"upstream_id\":\"lab-whoami\",\"create_time\":1797137593}}",
  "erro": null
};

export const RESPOSTAS: Record<string, unknown> = {
  'GET /v1/sistema/saude': getSistemaSaude,
  'GET /v1/sistema/status': getSistemaStatus,
  'GET /v1/sistema/credenciais': getSistemaCredenciais,
  'POST /v1/sistema/preparar': postSistemaPreparar,
  'POST /v1/gateway/requisicao': postGatewayRequisicao,
  'GET /v1/rotas': getRotas,
  'PUT /v1/rotas/lab-produtos': putRotasLabProdutos,
  'GET /v1/balanceamento': getBalanceamento,
  'PUT /v1/balanceamento': putBalanceamento,
  'GET /v1/plugins': getPlugins,
  'PUT /v1/plugins/rota': putPluginsRota,
  'GET /v1/plugins/schema/limit-count': getPluginsSchemaLimitCount,
  'GET /v1/canary': getCanary,
  'PUT /v1/canary': putCanary,
  'GET /v1/limites': getLimites,
  'PUT /v1/limites': putLimites,
  'POST /v1/gateway/rajada': postGatewayRajada,
  'GET /v1/limites/valkey': getLimitesValkey,
  'GET /v1/autenticacao': getAutenticacao,
  'POST /v1/autenticacao/jwt': postAutenticacaoJwt,
  'POST /v1/autenticacao/keycloak/token': postAutenticacaoKeycloakToken,
  'POST /v1/autenticacao/comparar': postAutenticacaoComparar,
  'GET /v1/opa': getOpa,
  'POST /v1/opa/testar': postOpaTestar,
  'GET /v1/resiliencia': getResiliencia,
  'GET /v1/metricas/logger': getMetricasLogger,
  'GET /v1/metricas': getMetricas,
  'GET /v1/receptor': getReceptor,
  'POST /v1/console': postConsole,
};
