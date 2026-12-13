/** Tipo visual de um módulo: corresponde à área do gateway que ele explora. */
export type TipoModulo =
  | 'sistema'
  | 'rota'
  | 'upstream'
  | 'plugin'
  | 'limite'
  | 'auth'
  | 'opa'
  | 'trafego'
  | 'resiliencia'
  | 'metrica'
  | 'api';

export type GrupoModulo =
  'Fundamentos' | 'Tráfego' | 'Segurança na borda' | 'Operação e ferramentas';

export interface ModuloLab {
  /** Rota do Angular ('' = início). */
  rota: string;
  titulo: string;
  tipo: TipoModulo;
  /** Endereço no APISIX que o módulo mais usa (objeto da Admin API ou rota do gateway): aparece na navegação. */
  caminho: string;
  /** O que o aluno aprende ali, em uma frase. */
  aprende: string;
  grupo: GrupoModulo;
}

export const ROTULO_TIPO: Record<TipoModulo, string> = {
  sistema: 'SISTEMA',
  rota: 'ROTA',
  upstream: 'UPSTREAM',
  plugin: 'PLUGIN',
  limite: 'LIMITE',
  auth: 'AUTH',
  opa: 'OPA',
  trafego: 'TRÁFEGO',
  resiliencia: 'RESILIÊNCIA',
  metrica: 'MÉTRICA',
  api: 'API',
};

export const GRUPOS: readonly GrupoModulo[] = [
  'Fundamentos',
  'Tráfego',
  'Segurança na borda',
  'Operação e ferramentas',
];

export const MODULOS: readonly ModuloLab[] = [
  {
    rota: '',
    titulo: 'Início e visão geral',
    tipo: 'sistema',
    caminho: '/apisix/admin/plugins/list',
    aprende: 'Versão, plugins disponíveis, objetos no etcd e a primeira requisição pelo gateway.',
    grupo: 'Fundamentos',
  },
  {
    rota: 'rotas',
    titulo: 'Rotas, serviços e upstreams',
    tipo: 'rota',
    caminho: '/apisix/admin/routes',
    aprende:
      'Uma rota criada pela Admin API vale no gateway na hora, sem reload, e mora numa chave do etcd.',
    grupo: 'Fundamentos',
  },
  {
    rota: 'balanceamento',
    titulo: 'Balanceamento e health checks',
    tipo: 'upstream',
    caminho: '/apisix/admin/upstreams/lab-whoami',
    aprende:
      'Pesos, chash, least_conn e ewma; health check ativo e passivo tirando e devolvendo nós.',
    grupo: 'Tráfego',
  },
  {
    rota: 'plugins',
    titulo: 'Plugins e transformação',
    tipo: 'plugin',
    caminho: '/plugins/* → httpbin',
    aprende: 'proxy-rewrite, response-rewrite e cors; plugin config reaproveitado e global rule.',
    grupo: 'Tráfego',
  },
  {
    rota: 'canary',
    titulo: 'Canary e tráfego',
    tipo: 'trafego',
    caminho: '/canary/* · traffic-split',
    aprende:
      'Uma fatia por peso, só quem manda X-Canary, blue-green e o espelho que não afeta a resposta.',
    grupo: 'Tráfego',
  },
  {
    rota: 'limites',
    titulo: 'Rate limiting',
    tipo: 'limite',
    caminho: '/limites/* · limit-count',
    aprende: 'limit-count local × redis (contador no Valkey), limit-req com burst e limit-conn.',
    grupo: 'Segurança na borda',
  },
  {
    rota: 'autenticacao',
    titulo: 'Autenticação',
    tipo: 'auth',
    caminho: '/auth/* · consumers',
    aprende:
      'key-auth, basic-auth, jwt-auth e openid-connect (Keycloak): o upstream só vê a identidade.',
    grupo: 'Segurança na borda',
  },
  {
    rota: 'opa',
    titulo: 'Autorização com OPA',
    tipo: 'opa',
    caminho: '/opa/* · data.lab.gateway',
    aprende: 'O gateway aplica e o OPA decide: cliente lê, vendedor cria, gerente apaga.',
    grupo: 'Segurança na borda',
  },
  {
    rota: 'resiliencia',
    titulo: 'Resiliência',
    tipo: 'resiliencia',
    caminho: '/resiliencia/* · api-breaker',
    aprende: 'Timeout da rota, retries no upstream e o circuit breaker que para de insistir.',
    grupo: 'Operação e ferramentas',
  },
  {
    rota: 'metricas',
    titulo: 'Observabilidade',
    tipo: 'metrica',
    caminho: ':29091/apisix/prometheus/metrics',
    aprende: 'Métricas Prometheus por rota e status, logs em lote do http-logger e o X-Request-Id.',
    grupo: 'Operação e ferramentas',
  },
  {
    rota: 'console',
    titulo: 'Console',
    tipo: 'api',
    caminho: '/apisix/admin/* · gateway',
    aprende:
      'Chamada livre à Admin API (escrita só em lab-* e teste-*) ou ao gateway, com o curl equivalente.',
    grupo: 'Operação e ferramentas',
  },
];
