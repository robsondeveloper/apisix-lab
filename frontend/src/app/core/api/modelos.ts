// Tipos do contrato da API do lab: espelho do docs/API.md (e dos DTOs do backend).
// O teste de acessibilidade usa respostas gravadas do backend real tipadas com estes tipos,
// o que também segura o contrato.

/** JSON arbitrário (plugins de uma rota, schema, valor de uma chave do etcd...). */
export type Json = unknown;

// ---------------------------------------------------------------------------------------------
// Envelope didático
// ---------------------------------------------------------------------------------------------

export type AlvoChamada =
  | 'APISIX_ADMIN'
  | 'APISIX_CONTROL'
  | 'GATEWAY'
  | 'ETCD'
  | 'VALKEY'
  | 'KEYCLOAK'
  | 'OPA'
  | 'PROMETHEUS'
  | 'EVENTO';

export interface Chamada {
  alvo: AlvoChamada;
  cli: string | null;
  metodo: string;
  caminho: string;
  status: number | null;
  duracaoMs: number;
  identidade: string | null;
  cabecalhos: string[];
  corpo: string | null;
  resposta: string | null;
  erro: string | null;
}

export interface Resultado<T> {
  dados: T;
  chamadas: Chamada[];
  duracaoMs: number;
}

export interface Erro {
  status: number;
  mensagem: string;
  chamadas: Chamada[];
}

// ---------------------------------------------------------------------------------------------
// Tipos comuns
// ---------------------------------------------------------------------------------------------

/** Uma requisição pelo gateway, vista do lado do cliente. */
export interface RespostaGateway {
  metodo: string;
  caminho: string;
  status: number;
  duracaoMs: number;
  cabecalhos: Record<string, string>;
  corpo: string | null;
  /** Nome do whoami que respondeu ("v1", "v2"), quando dá para saber. */
  servidor: string | null;
  /** true quando o próprio APISIX respondeu (404, 401, 429, 503 do disjuntor), sem chegar ao upstream. */
  recusadaPeloGateway: boolean;
}

export interface Rajada {
  total: number;
  duracaoMs: number;
  porStatus: Record<string, number>;
  porServidor: Record<string, number>;
  respostas: RespostaGateway[];
}

export interface ChaveEtcd {
  chave: string;
  valor: Json;
  createRevision: number;
  modRevision: number;
  versao: number;
  revisaoCluster: number;
}

export interface Remocao {
  nome: string;
  removido: boolean;
}

// ---------------------------------------------------------------------------------------------
// Sistema
// ---------------------------------------------------------------------------------------------

export type EstadoSaude = 'ATIVO' | 'DEGRADADO' | 'INDISPONIVEL';
export type SituacaoPasso = 'CRIADO' | 'JA_EXISTIA' | 'ATUALIZADO';

export interface Saude {
  estado: EstadoSaude;
  versao: string | null;
  latenciaMs: number;
  detalhe: string;
}

export interface ApisixResumo {
  versao: string | null;
  plugins: number;
  rotas: number;
  upstreams: number;
  servicos: number;
  consumers: number;
  globalRules: number;
  pluginConfigs: number;
}

export interface EtcdResumo {
  revisao: number;
  chaves: number;
  porTipo: Record<string, number>;
}

export interface Dependencia {
  nome: string;
  disponivel: boolean;
  detalhe: string;
}

export interface Status {
  apisix: ApisixResumo;
  etcd: EtcdResumo;
  dependencias: Dependencia[];
  eventosRecebidos: number;
}

export interface PassoPreparacao {
  descricao: string;
  situacao: SituacaoPasso;
}

export interface Preparacao {
  passos: PassoPreparacao[];
}

export interface Endereco {
  nome: string;
  url: string;
}

export interface Persona {
  usuario: string;
  senha: string;
  papel: string;
  descricao: string;
}

export interface ConsumerCredencial {
  username: string;
  plugins: string[];
  credencial: string;
}

export interface Credenciais {
  enderecos: Endereco[];
  adminKey: string;
  personas: Persona[];
  consumers: ConsumerCredencial[];
  comandos: string[];
}

// ---------------------------------------------------------------------------------------------
// Gateway e etcd
// ---------------------------------------------------------------------------------------------

export interface RequisicaoGateway {
  metodo: string;
  caminho: string;
  cabecalhos?: Record<string, string>;
  corpo?: string | null;
}

export interface PedidoRajada {
  metodo: string;
  caminho: string;
  quantidade: number;
  concorrentes?: boolean;
  cabecalhos?: Record<string, string>;
}

export interface ItemEtcd {
  chave: string;
  modRevision: number;
  versao: number;
}

export interface ListaEtcd {
  prefixo: string;
  revisao: number;
  chaves: ItemEtcd[];
}

// ---------------------------------------------------------------------------------------------
// Módulo 2: rotas
// ---------------------------------------------------------------------------------------------

export interface RotaResumo {
  id: string;
  uri: string | null;
  metodos: string[];
  host: string | null;
  upstreamId: string | null;
  servicoId: string | null;
  pluginConfigId: string | null;
  plugins: string[];
  atualizadaEm: string | null;
}

export interface UpstreamResumo {
  id: string;
  tipo: string;
  nos: Record<string, number>;
}

export interface ServicoResumo {
  id: string;
  upstreamId: string | null;
  plugins: string[];
}

export interface Recursos {
  rotas: RotaResumo[];
  upstreams: UpstreamResumo[];
  servicos: ServicoResumo[];
}

export interface PedidoRota {
  uri: string;
  metodos?: string[];
  host?: string | null;
  upstreamId?: string | null;
  servicoId?: string | null;
}

export interface RotaGravada {
  id: string;
  enviado: Json;
  gravado: Json;
  etcd: ChaveEtcd;
}

export interface PedidoServico {
  upstreamId: string;
  prefixoRemovido?: string | null;
}

// ---------------------------------------------------------------------------------------------
// Módulo 3: balanceamento
// ---------------------------------------------------------------------------------------------

export type TipoBalanceamento = 'roundrobin' | 'chash' | 'least_conn' | 'ewma';
export type ChaveHash = 'remote_addr' | 'http_x_cliente';

export interface NoSaude {
  no: string;
  ip: string | null;
  estado: string;
  contadores: Record<string, number>;
}

export interface Balanceamento {
  tipo: TipoBalanceamento;
  chave: ChaveHash | null;
  pesos: Record<string, number>;
  healthCheckAtivo: boolean;
  healthCheckPassivo: boolean;
  nos: NoSaude[];
}

export interface PedidoBalanceamento {
  tipo: TipoBalanceamento;
  pesoV1: number;
  pesoV2: number;
  chave?: ChaveHash | null;
  healthCheckAtivo: boolean;
  healthCheckPassivo: boolean;
}

// ---------------------------------------------------------------------------------------------
// Módulo 4: plugins
// ---------------------------------------------------------------------------------------------

export interface EstadoPlugins {
  disponiveis: string[];
  rota: Json;
  pluginConfigId: string | null;
  pluginConfig: Json;
  globalRule: Json | null;
}

export interface Cabecalho {
  nome: string;
  valor: string;
}

export interface PedidoPluginsRota {
  cabecalhoUpstream?: Cabecalho | null;
  cabecalhoResposta?: Cabecalho | null;
  cors: boolean;
  usarPluginConfig: boolean;
}

export interface PedidoGlobal {
  ativo: boolean;
  valor?: string | null;
}

// ---------------------------------------------------------------------------------------------
// Módulo 5: limites
// ---------------------------------------------------------------------------------------------

export type PluginLimite = 'limit-count' | 'limit-req' | 'limit-conn';

export interface EstadoLimites {
  plugin: PluginLimite | null;
  configuracao: Json;
}

export interface PedidoLimites {
  plugin: PluginLimite;
  politica?: 'local' | 'redis';
  quantidade?: number;
  janelaSegundos?: number;
  taxa?: number;
  burst?: number;
  conexoes?: number;
}

export interface ChaveValkey {
  chave: string;
  tipo: string;
  valor: string | null;
  ttlSegundos: number;
}

// ---------------------------------------------------------------------------------------------
// Módulo 6: autenticação
// ---------------------------------------------------------------------------------------------

export type ModoAutenticacao = 'nenhum' | 'key-auth' | 'basic-auth' | 'jwt-auth' | 'openid-connect';
export type ValidacaoOidc = 'jwks' | 'introspeccao';

export interface ConsumerResumo {
  username: string;
  plugins: string[];
}

export interface EstadoAutenticacao {
  modo: ModoAutenticacao;
  validacao: ValidacaoOidc | null;
  esconderCredencial: boolean;
  rota: Json;
  consumers: ConsumerResumo[];
}

export interface PedidoAutenticacao {
  modo: ModoAutenticacao;
  validacao?: ValidacaoOidc | null;
  esconderCredencial: boolean;
}

export interface TokenGerado {
  /** Inteiro, por exceção didática: a tela o usa nas requisições. */
  token: string;
  cabecalho: Json;
  payload: Json;
}

export interface PedidoJwt {
  /** Negativo = já vencido. */
  expiraEmSegundos: number;
}
export interface PedidoTokenKeycloak {
  usuario: string;
  /** Client teste-ropc-curto (5 s): o backend espera vencer antes de devolver. */
  curto: boolean;
}
export interface PedidoComparar {
  usuario: string;
}
export interface PedidoPolitica {
  rego: string;
}
export interface Medicao {
  /** Primeira requisição de cada token novo (sem cache). */
  primeiraMs: number;
  /** Requisições seguintes com o mesmo token (resultado em cache). */
  seguintesMs: number;
  status: Record<string, number>;
}

export interface Comparacao {
  jwks: Medicao;
  introspeccao: Medicao;
}

// ---------------------------------------------------------------------------------------------
// Módulo 7: OPA
// ---------------------------------------------------------------------------------------------

export interface EstadoOpa {
  politica: string | null;
  rota: Json;
}

export interface DecisaoOpa {
  allow?: boolean;
  reason?: string;
  status_code?: number;
  headers?: Record<string, string>;
}

export interface TesteOpa {
  input: Json;
  decisao: DecisaoOpa;
  gateway: RespostaGateway;
}

export interface PedidoTesteOpa {
  usuario: string;
  metodo: string;
  caminho: string;
}

// ---------------------------------------------------------------------------------------------
// Módulo 8: canary
// ---------------------------------------------------------------------------------------------

export type ModoCanary = 'peso' | 'cabecalho' | 'blue-green';

export interface EstadoCanary {
  modo: ModoCanary;
  pesoV2: number;
  upstreamAtivo: 'v1' | 'v2';
  espelho: boolean;
  rota: Json;
}

export interface PedidoCanary {
  modo: ModoCanary;
  pesoV2: number;
  upstreamAtivo?: 'v1' | 'v2';
  espelho: boolean;
}

// ---------------------------------------------------------------------------------------------
// Módulo 9: resiliência
// ---------------------------------------------------------------------------------------------

export interface EstadoResiliencia {
  timeoutSegundos: number;
  retries: number;
  disjuntor: boolean;
  falhas: number;
  maxDisjuntorSegundos: number;
  codigoDisjuntor: number;
  rota: Json;
  upstream: Json;
}

export interface PedidoResiliencia {
  timeoutSegundos: number;
  retries: number;
  disjuntor: boolean;
  falhas: number;
  maxDisjuntorSegundos: number;
  codigoDisjuntor: number;
}

// ---------------------------------------------------------------------------------------------
// Módulo 10: métricas e receptor
// ---------------------------------------------------------------------------------------------

export interface Serie {
  rota: string;
  rotulo: string;
  valor: number;
}

export interface Metricas {
  status: Serie[];
  latencia: Serie[];
  banda: Serie[];
  etcdAlcancavel: boolean;
  conexoes: Record<string, number>;
  linhas: number;
  texto: string;
}

export interface Logger {
  ativo: boolean;
  lote: number;
  esperaSegundos: number;
}

export interface PedidoLogger {
  ativo: boolean;
  lote?: number;
  esperaSegundos?: number;
}

export interface LogRecebido {
  momento: string;
  rota: string | null;
  metodo: string | null;
  uri: string | null;
  status: number | null;
  latenciaMs: number | null;
  latenciaUpstreamMs: number | null;
  requestId: string | null;
  consumer: string | null;
  upstream: string | null;
  clienteIp: string | null;
}

export interface EspelhoRecebido {
  momento: string;
  metodo: string;
  caminho: string;
  cabecalhos: Record<string, string>;
  corpo: string | null;
}

export type TipoEventoReceptor = 'LOG' | 'ESPELHO' | 'PING';

export interface EventoReceptor {
  tipo: TipoEventoReceptor;
  momento: string;
  resumo: string;
  logs: LogRecebido[] | null;
  espelho: EspelhoRecebido | null;
  chamada: Chamada | null;
}

export interface Recebidos {
  logs: LogRecebido[];
  espelhos: EspelhoRecebido[];
  totalLogs: number;
  totalEspelhos: number;
}

// ---------------------------------------------------------------------------------------------
// Módulo 11: console
// ---------------------------------------------------------------------------------------------

export type DestinoConsole = 'ADMIN' | 'GATEWAY';

export interface PedidoConsole {
  destino: DestinoConsole;
  metodo: string;
  caminho: string;
  cabecalhos?: Record<string, string>;
  corpo?: string | null;
}

export interface RespostaConsole {
  status: number;
  duracaoMs: number;
  cabecalhos: Record<string, string>;
  corpo: string | null;
}
