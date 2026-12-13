package br.gov.mt.pjc.apisixlab.features.sistema.services;

import br.gov.mt.pjc.apisixlab.features.receptor.services.ReceptorService;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.ApisixResumoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.ConsumerCredencialDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.CredenciaisDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.DependenciaDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.EnderecoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.EtcdResumoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.PersonaDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.SaudeDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.StatusDto;
import br.gov.mt.pjc.apisixlab.features.sistema.enums.EstadoServidorEnum;
import br.gov.mt.pjc.apisixlab.features.opa.services.OpaGatewayService;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.ControlClient;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChaveEtcdDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.etcd.EtcdClient;
import br.gov.mt.pjc.apisixlab.shared.http.DependenciaIndisponivelException;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.keycloak.KeycloakClient;
import br.gov.mt.pjc.apisixlab.shared.prometheus.PrometheusClient;
import br.gov.mt.pjc.apisixlab.shared.util.CliUtils;
import br.gov.mt.pjc.apisixlab.shared.valkey.ValkeyInstrumentado;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

@ApplicationScoped
public class SistemaService {

    @Inject
    AdminClient admin;

    @Inject
    ControlClient control;

    @Inject
    EtcdClient etcd;

    @Inject
    KeycloakClient keycloak;

    @Inject
    ValkeyInstrumentado valkey;

    @Inject
    PrometheusClient prometheus;

    @Inject
    OpaGatewayService opaGateway;

    @Inject
    PreparacaoService preparacao;

    @Inject
    ReceptorService receptor;

    @Inject
    RegistroChamadas registro;

    private volatile String versaoConhecida;

    /** Badge: Admin API no ar (versão pelo cabeçalho Server), objetos do lab e política do OPA presentes. Nunca falha. */
    public ResultadoDto<SaudeDto> saude() {
        long inicio = System.nanoTime();
        try {
            RespostaHttp rota = admin.exigir(Requisicao.get(AdminClient.caminho("routes", Lab.ROTA_WHOAMI)).aceitar(404));
            double latencia = RegistroChamadas.duracaoMs(inicio);
            versaoConhecida = versao(rota.cabecalho("server"));
            List<String> problemas = new ArrayList<>();
            if (rota.getStatus() == 404) {
                problemas.add("a rota lab-whoami não existe (etcd recriado?)");
            }
            if (admin.ler("global_rules", Lab.GLOBAL_OBSERVABILIDADE).isMissingNode()) {
                problemas.add("falta a global rule lab-observabilidade");
            }
            try {
                if (!opaGateway.politicaPresente()) {
                    problemas.add("falta a política lab-gateway no OPA (container recriado?)");
                }
            } catch (RuntimeException e) {
                problemas.add("o OPA não respondeu");
            }
            if (problemas.isEmpty()) {
                return registro.resultado(new SaudeDto(EstadoServidorEnum.ATIVO.name(), versaoConhecida, latencia,
                        "APISIX e etcd no ar; objetos do lab presentes"));
            }
            return registro.resultado(new SaudeDto(EstadoServidorEnum.DEGRADADO.name(), versaoConhecida, latencia,
                    String.join("; ", problemas) + ": use Preparar"));
        } catch (DependenciaIndisponivelException e) {
            return registro.resultado(new SaudeDto(EstadoServidorEnum.INDISPONIVEL.name(), null, RegistroChamadas.duracaoMs(inicio), e.getMessage()));
        } catch (RuntimeException e) {
            return registro.resultado(new SaudeDto(EstadoServidorEnum.DEGRADADO.name(), versaoConhecida, RegistroChamadas.duracaoMs(inicio),
                    e.getMessage()));
        }
    }

    /** "APISIX/3.21.0" → "3.21.0". */
    static String versao(String servidor) {
        if (servidor == null) {
            return null;
        }
        int barra = servidor.indexOf('/');
        return barra < 0 ? servidor : servidor.substring(barra + 1);
    }

    public ResultadoDto<StatusDto> status() {
        RespostaHttp lista = admin.exigir(Requisicao.get(AdminClient.BASE + "/plugins/list"));
        String servidor = versao(lista.cabecalho("server"));
        if (servidor != null) {
            versaoConhecida = servidor;
        }
        ApisixResumoDto apisix = new ApisixResumoDto(versaoConhecida, lista.getJson().size(), admin.listar("routes").size(),
                admin.listar("upstreams").size(), admin.listar("services").size(), admin.listar("consumers").size(),
                admin.listar("global_rules").size(), admin.listar("plugin_configs").size());
        EtcdResumoDto resumoEtcd;
        try {
            EtcdClient.Faixa faixa = etcd.porPrefixo("/apisix/", true);
            Map<String, Integer> porTipo = new TreeMap<>();
            for (ChaveEtcdDto chave : faixa.chaves()) {
                String[] partes = chave.chave().split("/");
                if (partes.length > 3) {
                    porTipo.merge(partes[2], 1, Integer::sum);
                }
            }
            resumoEtcd = new EtcdResumoDto(faixa.revisao(), faixa.chaves().size(), porTipo);
        } catch (RuntimeException e) {
            resumoEtcd = new EtcdResumoDto(0, 0, Map.of());
        }
        List<DependenciaDto> dependencias = new ArrayList<>();
        dependencias.add(dependencia("Control API", () -> control.responde("/v1/healthcheck") ? "porta 9090 (rede interna)" : null));
        dependencias.add(dependencia("Prometheus (exportador)", () -> prometheus.responde(PrometheusClient.CAMINHO) ? "porta 29091" : null));
        dependencias.add(dependencia("Keycloak", () -> keycloak.responde("/realms/" + Lab.REALM) ? "realm lab" : null));
        dependencias.add(dependencia("OPA", () -> opaGateway.politicaCarregada() != null ? "política lab-gateway carregada" : null));
        dependencias.add(dependencia("Valkey", () -> valkey.responde() ? "PING → PONG" : null));
        return registro.resultado(new StatusDto(apisix, resumoEtcd, dependencias, receptor.total()));
    }

    private static DependenciaDto dependencia(String nome, Supplier<String> teste) {
        try {
            String detalhe = teste.get();
            return new DependenciaDto(nome, detalhe != null, detalhe == null ? "respondeu, mas sem o que o lab precisa: use Preparar" : detalhe);
        } catch (RuntimeException e) {
            return new DependenciaDto(nome, false, e.getMessage());
        }
    }

    public ResultadoDto<PreparacaoDto> preparar() {
        return registro.resultado(preparacao.preparar());
    }

    public ResultadoDto<PreparacaoDto> recriar() {
        return registro.resultado(preparacao.recriar());
    }

    /** Tudo o que se precisa para repetir os roteiros fora do lab. APENAS PARA ESTUDO. */
    public ResultadoDto<CredenciaisDto> credenciais() {
        List<EnderecoDto> enderecos = List.of(
                new EnderecoDto("Frontend do lab", Lab.FRONTEND_HOST),
                new EnderecoDto("Gateway (plano de dados)", Lab.GATEWAY_HOST),
                new EnderecoDto("Admin API (plano de controle)", Lab.ADMIN_HOST + AdminClient.BASE + "/routes"),
                new EnderecoDto("APISIX Dashboard (embutido, pede a admin key)", Lab.ADMIN_HOST + "/ui/"),
                new EnderecoDto("Métricas Prometheus", Lab.PROMETHEUS_HOST + PrometheusClient.CAMINHO),
                new EnderecoDto("Console do Keycloak (admin / admin)", Lab.KEYCLOAK_HOST + "/admin/master/console/#/lab"),
                new EnderecoDto("Swagger UI do backend", Lab.BACKEND_HOST + "/q/swagger-ui"));
        List<PersonaDto> personas = Lab.PERSONAS.stream().map(p -> new PersonaDto(p.usuario(), p.senha(), p.papel(), p.descricao())).toList();
        List<ConsumerCredencialDto> consumers = List.of(
                new ConsumerCredencialDto(Lab.CONSUMER_ANA, List.of("key-auth", "basic-auth"),
                        "apikey: " + Lab.CHAVE_ANA + " · basic: " + Lab.BASIC_USUARIO_ANA + " / " + Lab.BASIC_SENHA_ANA),
                new ConsumerCredencialDto(Lab.CONSUMER_APP, List.of("jwt-auth"),
                        "key: " + Lab.JWT_KEY_APP + " · secret HS256: " + Lab.JWT_SEGREDO_APP));
        List<String> comandos = List.of(
                "export " + Lab.VARIAVEL_ADMIN_KEY + "=" + admin.adminKey(),
                CliUtils.curlAdmin("GET", AdminClient.BASE + "/routes", null) + " | jq '.list[].value.id'",
                "curl -s " + Lab.GATEWAY_HOST + "/whoami/",
                "curl -s -H 'apikey: " + Lab.CHAVE_ANA + "' " + Lab.GATEWAY_HOST + "/auth/headers",
                CliUtils.etcdctl("/apisix/routes/", true, true),
                CliUtils.valkeyCli("--scan", "--pattern", "plugin-limit-*"),
                "curl -sN " + Lab.BACKEND_HOST + "/v1/receptor/eventos");
        return registro.resultado(new CredenciaisDto(enderecos, admin.adminKey(), personas, consumers, comandos));
    }

}
