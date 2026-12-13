package br.gov.mt.pjc.apisixlab.features.receptor.services;

import br.gov.mt.pjc.apisixlab.features.receptor.dtos.EspelhoRecebidoDto;
import br.gov.mt.pjc.apisixlab.features.receptor.dtos.EventoReceptorDto;
import br.gov.mt.pjc.apisixlab.features.receptor.dtos.LogRecebidoDto;
import br.gov.mt.pjc.apisixlab.features.receptor.dtos.RecebidosDto;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.operators.multi.processors.BroadcastProcessor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Recebe o que o APISIX envia ao backend: lotes do {@code http-logger} e cópias do {@code proxy-mirror}.
 * Guarda os últimos 500 de cada em memória e repassa tudo ao navegador pelo SSE {@code /v1/receptor/eventos}.
 */
@ApplicationScoped
public class ReceptorService {

    private static final Logger LOG = Logger.getLogger(ReceptorService.class);
    private static final int LIMITE = 500;
    private static final String CLI_SSE = "curl -sN " + Lab.BACKEND_HOST + "/v1/receptor/eventos";
    /** Cabeçalhos da cópia espelhada que contam a história (o resto é ruído). */
    private static final List<String> CABECALHOS_ESPELHO = List.of("host", "user-agent", "x-request-id", "x-canary",
            "x-forwarded-for", "content-type", "authorization", "apikey");

    @Inject
    JsonMapper json;

    private final Deque<LogRecebidoDto> logs = new ConcurrentLinkedDeque<>();
    private final Deque<EspelhoRecebidoDto> espelhos = new ConcurrentLinkedDeque<>();
    private final AtomicLong totalLogs = new AtomicLong();
    private final AtomicLong totalEspelhos = new AtomicLong();
    private final BroadcastProcessor<EventoReceptorDto> processador = BroadcastProcessor.create();

    /** Fluxo para o SSE: eventos reais + um "PING" a cada 20 s, que mantém a conexão viva. */
    public Multi<EventoReceptorDto> fluxo() {
        Multi<EventoReceptorDto> pings = Multi.createFrom().ticks().every(Duration.ofSeconds(20))
                .map(t -> new EventoReceptorDto("PING", agora(), "conexão viva", null, null, null));
        return Multi.createBy().merging().streams(processador, pings);
    }

    public RecebidosDto recebidos() {
        return new RecebidosDto(List.copyOf(logs), List.copyOf(espelhos), totalLogs.get(), totalEspelhos.get());
    }

    public long total() {
        return totalLogs.get() + totalEspelhos.get();
    }

    public void limpar() {
        logs.clear();
        espelhos.clear();
        totalLogs.set(0);
        totalEspelhos.set(0);
    }

    /** POST /v1/receptor/logs: um array JSON (concat_method json) ou um objeto por linha (new_line). */
    public int receberLogs(String corpo) {
        long inicio = System.nanoTime();
        List<JsonNode> registros = new ArrayList<>();
        try {
            JsonNode lido = json.readTree(corpo);
            if (lido.isArray()) {
                lido.values().forEach(registros::add);
            } else {
                registros.add(lido);
            }
        } catch (JacksonException e) {
            for (String linha : corpo.split("\n")) {
                if (!linha.isBlank()) {
                    try {
                        registros.add(json.readTree(linha));
                    } catch (JacksonException ignorado) {
                        LOG.warnf("Linha de log ilegível: %s", linha);
                    }
                }
            }
        }
        List<LogRecebidoDto> novos = new ArrayList<>();
        for (JsonNode registro : registros) {
            LogRecebidoDto log = converter(registro);
            novos.add(log);
            logs.addFirst(log);
            totalLogs.incrementAndGet();
        }
        while (logs.size() > LIMITE) {
            logs.removeLast();
        }
        String resumo = "lote do http-logger com " + novos.size() + (novos.size() == 1 ? " registro" : " registros");
        ChamadaDto chamada = evento("POST /v1/receptor/logs (" + novos.size() + (novos.size() == 1 ? " registro)" : " registros)"),
                inicio, List.of(), MascaraUtils.truncar(json.writeValueAsString(MascaraUtils.mascarar(json.valueToTree(registros)))),
                "APISIX (http-logger)");
        emitir(new EventoReceptorDto("LOG", agora(), resumo, novos, null, chamada));
        return novos.size();
    }

    /** ANY /v1/receptor/espelho/**: uma cópia da requisição original, enviada pelo proxy-mirror. */
    public void receberEspelho(String metodo, String caminho, Map<String, String> cabecalhos, String corpo) {
        long inicio = System.nanoTime();
        Map<String, String> relevantes = new LinkedHashMap<>();
        for (String nome : CABECALHOS_ESPELHO) {
            String valor = cabecalhos.get(nome);
            if (valor != null) {
                relevantes.put(nome, MascaraUtils.mascararCabecalho(nome, valor));
            }
        }
        String corpoMascarado = corpo == null || corpo.isEmpty() ? null : MascaraUtils.truncar(MascaraUtils.mascararJwtsNoTexto(corpo));
        EspelhoRecebidoDto espelho = new EspelhoRecebidoDto(agora(), metodo, caminho, relevantes, corpoMascarado);
        espelhos.addFirst(espelho);
        totalEspelhos.incrementAndGet();
        while (espelhos.size() > LIMITE) {
            espelhos.removeLast();
        }
        List<String> linhas = new ArrayList<>();
        relevantes.forEach((nome, valor) -> linhas.add(nome + ": " + valor));
        ChamadaDto chamada = evento(metodo + " " + caminho, inicio, linhas, corpoMascarado, "APISIX (proxy-mirror)");
        emitir(new EventoReceptorDto("ESPELHO", agora(), "cópia espelhada: " + metodo + " " + caminho, null, espelho, chamada));
    }

    private LogRecebidoDto converter(JsonNode registro) {
        JsonNode requisicao = registro.path("request");
        JsonNode cabecalhos = requisicao.path("headers");
        String requestId = cabecalhos.path("x-request-id").asString(null);
        return new LogRecebidoDto(
                registro.has("start_time") ? Instant.ofEpochMilli(registro.path("start_time").asLong()).toString() : agora(),
                registro.path("route_id").asString(null),
                requisicao.path("method").asString(null),
                requisicao.path("uri").asString(null),
                registro.path("response").path("status").isNumber() ? registro.path("response").path("status").asInt() : null,
                numero(registro.path("latency")),
                numero(registro.path("upstream_latency")),
                requestId,
                registro.path("consumer").path("username").asString(null),
                registro.path("upstream").asString(null),
                registro.path("client_ip").asString(null));
    }

    private static Double numero(JsonNode no) {
        return no.isNumber() ? Math.round(no.asDouble() * 100) / 100.0 : null;
    }

    private ChamadaDto evento(String caminho, long inicio, List<String> cabecalhos, String corpo, String identidade) {
        return new ChamadaDto(ChamadaDto.ALVO_EVENTO, CLI_SSE, "EVENTO", caminho, 200,
                Math.round((System.nanoTime() - inicio) / 100_000.0) / 10.0, identidade, cabecalhos, corpo, null, null);
    }

    private synchronized void emitir(EventoReceptorDto evento) {
        processador.onNext(evento);
    }

    private static String agora() {
        return Instant.now().toString();
    }

    /** Cabeçalhos HTTP em minúsculas (para a cópia espelhada). */
    public static Map<String, String> minusculos(Map<String, List<String>> cabecalhos) {
        Map<String, String> mapa = new LinkedHashMap<>();
        cabecalhos.forEach((nome, valores) -> {
            if (!valores.isEmpty()) {
                mapa.put(nome.toLowerCase(Locale.ROOT), valores.getFirst());
            }
        });
        return mapa;
    }
}
