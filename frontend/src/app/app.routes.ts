import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'APISIX Lab',
    loadComponent: () =>
      import('./features/inicio/inicio-page/inicio-page').then((m) => m.InicioPage),
  },
  {
    path: 'rotas',
    title: 'Rotas, serviços e upstreams · APISIX Lab',
    loadComponent: () => import('./features/rotas/rotas-page/rotas-page').then((m) => m.RotasPage),
  },
  {
    path: 'balanceamento',
    title: 'Balanceamento e health checks · APISIX Lab',
    loadComponent: () =>
      import('./features/balanceamento/balanceamento-page/balanceamento-page').then(
        (m) => m.BalanceamentoPage,
      ),
  },
  {
    path: 'plugins',
    title: 'Plugins e transformação · APISIX Lab',
    loadComponent: () =>
      import('./features/plugins/plugins-page/plugins-page').then((m) => m.PluginsPage),
  },
  {
    path: 'canary',
    title: 'Canary e tráfego · APISIX Lab',
    loadComponent: () =>
      import('./features/canary/canary-page/canary-page').then((m) => m.CanaryPage),
  },
  {
    path: 'limites',
    title: 'Rate limiting · APISIX Lab',
    loadComponent: () =>
      import('./features/limites/limites-page/limites-page').then((m) => m.LimitesPage),
  },
  {
    path: 'autenticacao',
    title: 'Autenticação · APISIX Lab',
    loadComponent: () =>
      import('./features/autenticacao/autenticacao-page/autenticacao-page').then(
        (m) => m.AutenticacaoPage,
      ),
  },
  {
    path: 'opa',
    title: 'Autorização com OPA · APISIX Lab',
    loadComponent: () => import('./features/opa/opa-page/opa-page').then((m) => m.OpaPage),
  },
  {
    path: 'resiliencia',
    title: 'Resiliência · APISIX Lab',
    loadComponent: () =>
      import('./features/resiliencia/resiliencia-page/resiliencia-page').then(
        (m) => m.ResilienciaPage,
      ),
  },
  {
    path: 'metricas',
    title: 'Observabilidade · APISIX Lab',
    loadComponent: () =>
      import('./features/metricas/metricas-page/metricas-page').then((m) => m.MetricasPage),
  },
  {
    path: 'console',
    title: 'Console · APISIX Lab',
    loadComponent: () =>
      import('./features/console/console-page/console-page').then((m) => m.ConsolePage),
  },
  { path: '**', redirectTo: '' },
];
