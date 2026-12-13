package br.gov.mt.pjc.apisixlab.shared.http;

import br.gov.mt.pjc.apisixlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import io.quarkus.arc.Arc;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Ponto único de instrumentação HTTP: executa a requisição com o {@code HttpClient} do JDK e registra
 * uma {@link ChamadaDto} (mascarada e truncada) em {@link RegistroChamadas}. Todos os clientes HTTP do lab
 * (Admin API, Control API, gateway, etcd, Keycloak, OPA) passam por aqui.
 */
@ApplicationScoped
public class HttpInstrumentado {

    private static final Logger LOG = Logger.getLogger(HttpInstrumentado.class);
    private static final Duration TIMEOUT_PADRAO = Duration.ofSeconds(15);

    @Inject
    JsonMapper json;

    @Inject
    RegistroChamadas registro;

    private HttpClient http;

    @PostConstruct
    void inicializar() {
        http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /**
     * Executa e devolve a resposta qualquer que seja o status.
     *
     * @throws DependenciaIndisponivelException se o serviço não responder
     */
    public RespostaHttp executar(PedidoHttp pedido) {
        HttpRequest.Builder construtor = HttpRequest.newBuilder(URI.create(pedido.getUrl()))
                .timeout(pedido.getTimeout() == null ? TIMEOUT_PADRAO : pedido.getTimeout());
        pedido.getCabecalhos().forEach(construtor::header);
        if (pedido.getCorpo() != null && pedido.getCabecalhos().keySet().stream().noneMatch(c -> c.equalsIgnoreCase("Content-Type"))) {
            construtor.header("Content-Type", pedido.isFormulario() ? "application/x-www-form-urlencoded" : "application/json");
        }
        construtor.method(pedido.getMetodo(), pedido.getCorpo() == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(pedido.getCorpo()));

        long inicio = System.nanoTime();
        try {
            HttpResponse<String> respostaHttp = http.send(construtor.build(), HttpResponse.BodyHandlers.ofString());
            double duracao = RegistroChamadas.duracaoMs(inicio);
            Map<String, String> cabecalhos = new HashMap<>();
            respostaHttp.headers().map().forEach((nome, valores) -> {
                if (!valores.isEmpty()) {
                    cabecalhos.put(nome.toLowerCase(Locale.ROOT), valores.getFirst());
                }
            });
            RespostaHttp resposta = new RespostaHttp(respostaHttp.statusCode(), respostaHttp.body(),
                    lerJson(respostaHttp.body()), cabecalhos, duracao);
            LOG.debugf("%s %s -> %d (%.1f ms)", pedido.getMetodo(), pedido.getCaminho(), resposta.getStatus(), duracao);
            boolean esperado = pedido.isAceitarTodos() || resposta.sucesso() || pedido.getStatusAceitos().contains(resposta.getStatus());
            registrar(pedido, resposta.getStatus(), duracao, resposta, esperado ? null : mensagemErro(resposta));
            return resposta;
        } catch (HttpTimeoutException e) {
            registrar(pedido, null, RegistroChamadas.duracaoMs(inicio), null, "Timeout: o " + pedido.getServico() + " não respondeu");
            throw new DependenciaIndisponivelException(pedido.getServico(), base(pedido.getUrl()), true, e);
        } catch (IOException e) {
            registrar(pedido, null, RegistroChamadas.duracaoMs(inicio), null,
                    "Sem resposta do " + pedido.getServico() + ": " + e.getClass().getSimpleName());
            throw new DependenciaIndisponivelException(pedido.getServico(), base(pedido.getUrl()), false, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DependenciaIndisponivelException(pedido.getServico(), base(pedido.getUrl()), false, e);
        }
    }

    /**
     * Mensagem de erro da Admin API ({@code {"error_msg": "..."}}), do Keycloak ({@code {"error", "error_description"}}
     * ou {@code {"errorMessage"}}) ou do OPA ({@code {"code", "message", "errors": [{"message", "location": {"row", "col"}}]}}),
     * com linha e coluna quando o OPA informa.
     */
    public static String mensagemErro(RespostaHttp resposta) {
        JsonNode corpo = resposta.getJson();
        String erroApisix = texto(corpo, "error_msg");
        if (erroApisix != null) {
            return erroApisix;
        }
        String descricao = texto(corpo, "error_description");
        if (descricao != null) {
            return texto(corpo, "error") == null ? descricao : texto(corpo, "error") + ": " + descricao;
        }
        String erroKeycloak = texto(corpo, "errorMessage");
        if (erroKeycloak != null) {
            return erroKeycloak;
        }
        JsonNode erros = corpo.path("errors");
        if (erros.isArray() && !erros.isEmpty()) {
            List<String> partes = new ArrayList<>();
            for (JsonNode erro : erros.values()) {
                StringBuilder parte = new StringBuilder();
                String codigo = texto(erro, "code");
                if (codigo != null) {
                    parte.append(codigo).append(": ");
                }
                parte.append(erro.path("message").asString(erro.toString()));
                JsonNode local = erro.path("location");
                if (local.has("row")) {
                    parte.append(" (linha ").append(local.path("row").asInt()).append(", coluna ").append(local.path("col").asInt()).append(')');
                }
                partes.add(parte.toString());
            }
            return String.join("; ", partes);
        }
        String mensagem = texto(corpo, "message");
        String codigo = texto(corpo, "code");
        if (mensagem != null) {
            return codigo == null ? mensagem : codigo + ": " + mensagem;
        }
        if (codigo != null) {
            return codigo;
        }
        String texto = resposta.getTexto();
        if (texto != null && !texto.isBlank() && texto.length() < 300 && !texto.trim().startsWith("<")) {
            return "HTTP " + resposta.getStatus() + ": " + texto.trim();
        }
        return "HTTP " + resposta.getStatus();
    }

    private static String texto(JsonNode no, String campo) {
        JsonNode valor = no.path(campo);
        return valor.isString() && !valor.asString().isBlank() ? valor.asString() : null;
    }

    private void registrar(PedidoHttp pedido, Integer status, double duracao, RespostaHttp resposta, String erro) {
        if (!pedido.isRegistrada() || !Arc.container().requestContext().isActive()) {
            return;
        }
        registro.registrar(paraChamada(pedido, status, duracao, resposta, erro));
    }

    /** Monta a chamada mascarada. */
    public ChamadaDto paraChamada(PedidoHttp pedido, Integer status, double duracao, RespostaHttp resposta, String erro) {
        List<String> cabecalhos = new ArrayList<>();
        pedido.getCabecalhos().forEach((nome, valor) -> {
            if (!(nome.equalsIgnoreCase("Accept") && valor.equals("application/json"))) {
                cabecalhos.add(nome + ": " + MascaraUtils.mascararCabecalho(nome, valor));
            }
        });
        if (resposta != null) {
            for (String nome : pedido.getCabecalhosResposta()) {
                String valor = resposta.cabecalho(nome);
                if (valor != null) {
                    cabecalhos.add("← " + nome + ": " + MascaraUtils.mascararUrl(MascaraUtils.mascararCabecalho(nome, valor)));
                }
            }
        }
        return new ChamadaDto(
                pedido.getAlvo(),
                pedido.getCli(),
                pedido.getMetodo(),
                MascaraUtils.mascararUrl(pedido.getCaminho()),
                status,
                duracao,
                pedido.getIdentidade(),
                cabecalhos,
                textoCorpo(pedido),
                resposta == null ? null : textoResposta(resposta),
                erro);
    }

    private String textoCorpo(PedidoHttp pedido) {
        if (pedido.getCorpo() == null) {
            return null;
        }
        if (pedido.isFormulario()) {
            return MascaraUtils.truncar(MascaraUtils.mascararFormulario(pedido.getCorpo()));
        }
        JsonNode no = lerJson(pedido.getCorpo());
        return MascaraUtils.truncar(no.isMissingNode()
                ? MascaraUtils.mascararJwtsNoTexto(pedido.getCorpo())
                : json.writeValueAsString(MascaraUtils.mascarar(no)));
    }

    private String textoResposta(RespostaHttp resposta) {
        if (!resposta.getJson().isMissingNode()) {
            return MascaraUtils.truncar(json.writeValueAsString(MascaraUtils.mascarar(resposta.getJson())));
        }
        String texto = resposta.getTexto();
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return MascaraUtils.truncar(MascaraUtils.mascararJwtsNoTexto(texto));
    }

    public JsonNode lerJson(String corpo) {
        if (corpo == null || corpo.isBlank()) {
            return MissingNode.getInstance();
        }
        String aparado = corpo.trim();
        // Objeto, lista, número, booleano ou texto JSON
        if (!aparado.startsWith("{") && !aparado.startsWith("[") && !aparado.startsWith("\"")
                && !aparado.matches("-?\\d{1,18}(\\.\\d+)?|true|false|null")) {
            return MissingNode.getInstance();
        }
        try {
            return json.readTree(aparado);
        } catch (JacksonException e) {
            return MissingNode.getInstance();
        }
    }

    private static String base(String url) {
        URI uri = URI.create(url);
        return uri.getScheme() + "://" + uri.getAuthority();
    }
}
