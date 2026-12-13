package br.gov.mt.pjc.apisixlab.features.metricas.services;

import br.gov.mt.pjc.apisixlab.features.metricas.dtos.LoggerDto;
import br.gov.mt.pjc.apisixlab.features.metricas.dtos.LoggerRequestDto;
import br.gov.mt.pjc.apisixlab.features.metricas.dtos.MetricasDto;
import br.gov.mt.pjc.apisixlab.features.metricas.dtos.SerieDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.prometheus.PrometheusClient;
import br.gov.mt.pjc.apisixlab.shared.prometheus.PrometheusParser;
import br.gov.mt.pjc.apisixlab.shared.prometheus.PrometheusParser.Amostra;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Módulo 10: métricas (plugin prometheus, ligado pela global rule lab-observabilidade) e logs (http-logger
 * pela global rule lab-logs, mandando lotes ao receptor do backend).
 */
@ApplicationScoped
public class MetricasService {

    @Inject
    PrometheusClient prometheus;

    @Inject
    AdminClient admin;

    @Inject
    JsonMapper json;

    @ConfigProperty(name = "lab.receptor.url-interna")
    String receptor;

    /** Global rule lab-observabilidade: prometheus em todas as rotas, com o request-id para correlacionar. */
    public ObjectNode globalObservabilidade() {
        ObjectNode global = json.createObjectNode();
        ObjectNode plugins = global.putObject("plugins");
        plugins.putObject("prometheus").put("prefer_name", false);
        plugins.putObject("request-id").put("header_name", "X-Request-Id").put("include_in_response", true);
        return global;
    }

    public MetricasDto metricas() {
        String texto = prometheus.metricas();
        List<Amostra> amostras = PrometheusParser.ler(texto);
        Map<String, Double> status = new TreeMap<>();
        Map<String, double[]> latencia = new TreeMap<>();
        Map<String, Double> banda = new TreeMap<>();
        Map<String, Double> conexoes = new LinkedHashMap<>();
        boolean etcd = false;
        for (Amostra a : amostras) {
            switch (a.nome()) {
                case "apisix_http_status" -> status.merge(a.rotulo("route") + "|" + a.rotulo("code"), a.valor(), Double::sum);
                case "apisix_http_latency_sum" -> latencia.computeIfAbsent(a.rotulo("route") + "|" + a.rotulo("type"), k -> new double[2])[0] += a.valor();
                case "apisix_http_latency_count" -> latencia.computeIfAbsent(a.rotulo("route") + "|" + a.rotulo("type"), k -> new double[2])[1] += a.valor();
                case "apisix_bandwidth" -> banda.merge(a.rotulo("route") + "|" + a.rotulo("type"), a.valor(), Double::sum);
                case "apisix_etcd_reachable" -> etcd = a.valor() >= 1;
                case "apisix_nginx_http_current_connections" -> conexoes.put(a.rotulo("state"), a.valor());
                default -> {
                }
            }
        }
        List<SerieDto> latencias = new ArrayList<>();
        latencia.forEach((chave, v) -> {
            String[] partes = chave.split("\\|", 2);
            latencias.add(new SerieDto(partes[0], partes[1], v[1] == 0 ? 0 : Math.round(v[0] / v[1] * 100) / 100.0));
        });
        return new MetricasDto(series(status), latencias, series(banda), etcd, conexoes, amostras.size(), MascaraUtils.truncar(texto));
    }

    private static List<SerieDto> series(Map<String, Double> mapa) {
        List<SerieDto> lista = new ArrayList<>();
        mapa.forEach((chave, valor) -> {
            String[] partes = chave.split("\\|", 2);
            lista.add(new SerieDto(partes[0], partes[1], valor));
        });
        lista.sort(Comparator.comparing(SerieDto::rota).thenComparing(SerieDto::rotulo));
        return lista;
    }

    public LoggerDto logger() {
        JsonNode config = admin.ler("global_rules", Lab.GLOBAL_LOGS).path("plugins").path("http-logger");
        return new LoggerDto(!config.isMissingNode(), config.path("batch_max_size").asInt(5), config.path("inactive_timeout").asInt(3));
    }

    public LoggerDto configurarLogger(LoggerRequestDto pedido) {
        if (pedido.ativo()) {
            ObjectNode global = json.createObjectNode();
            ObjectNode logger = global.putObject("plugins").putObject("http-logger");
            logger.put("uri", receptor + "/v1/receptor/logs");
            logger.put("batch_max_size", pedido.loteOuPadrao());
            logger.put("inactive_timeout", pedido.esperaOuPadrao());
            logger.put("concat_method", "json");
            logger.put("include_req_body", false);
            admin.gravar("global_rules", Lab.GLOBAL_LOGS, global);
        } else {
            admin.apagar("global_rules", Lab.GLOBAL_LOGS);
        }
        return logger();
    }
}
