import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import {
  Comparacao,
  EstadoAutenticacao,
  ModoAutenticacao,
  PedidoAutenticacao,
  RespostaGateway,
  TokenGerado,
  ValidacaoOidc,
} from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, numeroDe, valorDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RespostaGatewayView } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { AutenticacaoApi } from '../autenticacao-api';

export const PERSONAS = ['ana', 'bruno', 'carla'] as const;

export type Credencial = 'nenhuma' | 'apikey' | 'basic' | 'jwt' | 'keycloak';

/** Cabeçalhos da requisição de teste para a credencial escolhida (os valores do lab são fixos e didáticos). */
export function cabecalhosPara(
  credencial: Credencial,
  token: string | null,
): Record<string, string> {
  switch (credencial) {
    case 'apikey':
      return { apikey: 'chave-da-ana' };
    case 'basic':
      return { Authorization: 'Basic ' + btoa('ana:senha-ana-123') };
    case 'jwt':
    case 'keycloak':
      return token ? { Authorization: 'Bearer ' + token } : {};
    default:
      return {};
  }
}

/** Contagem de status em uma linha: "200 × 10". */
export function status(contagem: Record<string, number>): string {
  return (
    Object.entries(contagem)
      .map(([s, n]) => `${s} × ${n}`)
      .join(', ') || '—'
  );
}

/** Credencial que combina com o modo da rota. */
export function credencialDoModo(modo: ModoAutenticacao): Credencial {
  const mapa: Record<ModoAutenticacao, Credencial> = {
    nenhum: 'nenhuma',
    'key-auth': 'apikey',
    'basic-auth': 'basic',
    'jwt-auth': 'jwt',
    'openid-connect': 'keycloak',
  };
  return mapa[modo];
}

@Component({
  selector: 'app-autenticacao-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson, RespostaGatewayView],
  templateUrl: './autenticacao-page.html',
  host: { class: 'pagina', 'data-tipo': 'auth' },
})
export class AutenticacaoPage {
  private readonly api = inject(AutenticacaoApi);
  private readonly gateway = inject(GatewayApi);

  protected readonly personas = PERSONAS;
  protected readonly estado = signal<EstadoAutenticacao | null>(null);
  protected readonly form = signal<PedidoAutenticacao>({
    modo: 'key-auth',
    validacao: 'jwks',
    esconderCredencial: true,
  });
  protected readonly credencial = signal<Credencial>('apikey');
  protected readonly expira = signal(300);
  protected readonly persona = signal<string>('ana');
  protected readonly jwtApp = signal<TokenGerado | null>(null);
  protected readonly tokenKeycloak = signal<(TokenGerado & { curto: boolean }) | null>(null);
  protected readonly resposta = signal<RespostaGateway | null>(null);
  protected readonly comparacao = signal<Comparacao | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly aguardando = signal<string | null>(null);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly tokenAtual = computed(() =>
    this.credencial() === 'jwt'
      ? (this.jwtApp()?.token ?? null)
      : this.credencial() === 'keycloak'
        ? (this.tokenKeycloak()?.token ?? null)
        : null,
  );

  protected readonly valorDe = valorDe;
  protected readonly status = status;
  protected readonly numeroDe = numeroDe;
  protected readonly marcadoDe = marcadoDe;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'key-auth',
      cli: 'curl -s -H "apikey: chave-da-ana" http://localhost:39080/auth/headers',
      descricao:
        'A chave identifica o consumer lab-ana; hide_credentials tira o cabeçalho antes do upstream.',
    },
    {
      endpoint: 'basic-auth',
      cli: 'curl -s -u ana:senha-ana-123 http://localhost:39080/auth/headers',
      descricao: 'Usuário e senha do consumer, em Base64 no Authorization.',
    },
    {
      endpoint: 'openid-connect (bearer_only)',
      cli: 'TOKEN=$(curl -s -d grant_type=password -d client_id=teste-ropc -d username=ana -d password=senha-ana-123 http://localhost:38401/realms/lab/protocol/openid-connect/token | jq -r .access_token); curl -s -H "Authorization: Bearer $TOKEN" http://localhost:39080/auth/headers',
      descricao: 'O APISIX valida o token do Keycloak: assinatura (JWKS) ou introspecção.',
    },
    {
      endpoint: 'PUT /apisix/admin/consumers/lab-ana',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/consumers/lab-ana',
      descricao:
        'Consumer com key-auth e basic-auth. O GET devolve as credenciais decifradas: o etcd guarda $ENC$.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => {
        this.estado.set(r.dados);
        this.form.set({
          modo: r.dados.modo,
          validacao: r.dados.validacao ?? 'jwks',
          esconderCredencial: r.dados.esconderCredencial,
        });
        this.credencial.set(credencialDoModo(r.dados.modo));
      },
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof PedidoAutenticacao>(
    chave: K,
    valor: PedidoAutenticacao[K],
  ): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
  }

  protected modoDe(evento: Event): ModoAutenticacao {
    return valorDe(evento) as ModoAutenticacao;
  }

  protected validacaoDe(evento: Event): ValidacaoOidc {
    return valorDe(evento) as ValidacaoOidc;
  }

  protected credencialDe(evento: Event): Credencial {
    return valorDe(evento) as Credencial;
  }

  protected aplicar(): Promise<void> {
    return this.executar(async () => {
      const f = this.form();
      const r = await firstValueFrom(
        this.api.configurar({ ...f, validacao: f.modo === 'openid-connect' ? f.validacao : null }),
      );
      this.estado.set(r.dados);
      this.credencial.set(credencialDoModo(r.dados.modo));
      this.resposta.set(null);
      this.aviso.set(`Rota lab-auth agora com ${r.dados.modo}.`);
    });
  }

  protected gerarJwt(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.jwt({ expiraEmSegundos: this.expira() }));
      this.jwtApp.set(r.dados);
      this.credencial.set('jwt');
    });
  }

  protected pedirToken(curto: boolean): Promise<void> {
    return this.executar(async () => {
      if (curto)
        this.aguardando.set('Pedindo um token de 5 s e esperando ele vencer (cerca de 7 s)…');
      const r = await firstValueFrom(this.api.tokenKeycloak({ usuario: this.persona(), curto }));
      this.tokenKeycloak.set({ ...r.dados, curto });
      this.credencial.set('keycloak');
    });
  }

  protected testar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(
        this.gateway.requisicao({
          metodo: 'GET',
          caminho: '/auth/headers',
          cabecalhos: cabecalhosPara(this.credencial(), this.tokenAtual()),
        }),
      );
      this.resposta.set(r.dados);
    });
  }

  protected comparar(): Promise<void> {
    return this.executar(async () => {
      this.aguardando.set('Medindo JWKS e introspecção com 5 tokens novos em cada…');
      const r = await firstValueFrom(this.api.comparar({ usuario: this.persona() }));
      this.comparacao.set(r.dados);
      this.carregar();
    });
  }

  private async executar(acao: () => Promise<void>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.aviso.set(null);
    try {
      await acao();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
      this.aguardando.set(null);
    }
  }
}
