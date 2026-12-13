package br.gov.mt.pjc.apisixlab.features.console.services;

import br.gov.mt.pjc.apisixlab.features.console.dtos.ConsoleRequestDto;
import br.gov.mt.pjc.apisixlab.features.console.dtos.ConsoleRespostaDto;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.apisix.GatewayClient;
import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import br.gov.mt.pjc.apisixlab.shared.http.Requisicao;
import br.gov.mt.pjc.apisixlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.apisixlab.shared.util.MascaraUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Módulo 11: console livre. Leitura vale para tudo; escrita na Admin API só em objetos do lab (ids lab-* e
 * teste-*), para o console não derrubar o que as outras telas montaram por engano.
 */
@ApplicationScoped
public class ConsoleService {

    /** Tipos em que o console pode escrever (com id lab-* ou teste-*). */
    private static final Set<String> TIPOS_ESCRITA = Set.of("routes", "services", "upstreams", "consumers", "plugin_configs",
            "consumer_groups", "global_rules");
    private static final Pattern CAMINHO_ADMIN = Pattern.compile("^/apisix/admin/([a-z_]+)(?:/([^/?]+))?(/[^?]*)?(\\?.*)?$");
    private static final Pattern ID_PERMITIDO = Pattern.compile("^(lab|teste)-[A-Za-z0-9_.-]+$");

    @Inject
    AdminClient admin;

    @Inject
    GatewayClient gateway;

    @Inject
    JsonMapper json;

    public ConsoleRespostaDto executar(ConsoleRequestDto pedido) {
        return "ADMIN".equals(pedido.destino()) ? admin(pedido) : gateway(pedido);
    }

    private ConsoleRespostaDto admin(ConsoleRequestDto pedido) {
        String metodo = pedido.metodo();
        verificarEscrita(metodo, pedido.caminho());
        JsonNode corpo = null;
        if (pedido.corpo() != null && !pedido.corpo().isBlank()) {
            try {
                corpo = json.readTree(pedido.corpo());
            } catch (JacksonException e) {
                throw new IllegalArgumentException("O corpo para a Admin API precisa ser JSON válido: " + e.getOriginalMessage());
            }
        }
        Requisicao requisicao = Requisicao.de(metodo, pedido.caminho()).aceitarTodos();
        if (corpo != null) {
            requisicao.corpo(corpo);
        }
        RespostaHttp resposta = admin.executar(requisicao);
        String texto = resposta.getJson() != null && !resposta.getJson().isMissingNode()
                ? json.writerWithDefaultPrettyPrinter().writeValueAsString(MascaraUtils.mascarar(resposta.getJson()))
                : resposta.getTexto();
        return new ConsoleRespostaDto(resposta.getStatus(), resposta.getDuracaoMs(), resposta.getCabecalhos(), MascaraUtils.truncar(texto));
    }

    /** Recusa (400) escritas fora do que o lab criou. */
    static void verificarEscrita(String metodo, String caminho) {
        String verbo = metodo.toUpperCase(Locale.ROOT);
        if (List.of("GET", "HEAD", "OPTIONS").contains(verbo)) {
            return;
        }
        Matcher m = CAMINHO_ADMIN.matcher(caminho);
        if (!m.matches()) {
            throw new IllegalArgumentException("Escrita só em caminhos /apisix/admin/{tipo}/{id}");
        }
        String tipo = m.group(1);
        String id = m.group(2);
        if (!TIPOS_ESCRITA.contains(tipo)) {
            throw new IllegalArgumentException("O console não escreve em " + tipo + " (só leitura): ssls, secrets, protos, stream_routes, "
                    + "plugin_metadata e configs afetam o gateway inteiro. Tipos com escrita: " + String.join(", ", TIPOS_ESCRITA.stream().sorted().toList()));
        }
        if (id == null) {
            throw new IllegalArgumentException("Informe o id no caminho (POST sem id gera um id aleatório, fora do padrão lab-*/teste-*): "
                    + "use PUT /apisix/admin/" + tipo + "/teste-algo");
        }
        if (!ID_PERMITIDO.matcher(id).matches()) {
            throw new IllegalArgumentException("O console só escreve em objetos do lab: o id precisa começar com lab- ou teste- (recebido: " + id + ")");
        }
    }

    private ConsoleRespostaDto gateway(ConsoleRequestDto pedido) {
        RespostaGatewayDto resposta = gateway.enviar(pedido.metodo(), pedido.caminho(), pedido.cabecalhosOuVazio(), pedido.corpo(), null,
                pedido.cabecalhosOuVazio());
        return new ConsoleRespostaDto(resposta.status(), resposta.duracaoMs(), resposta.cabecalhos(), resposta.corpo());
    }

}
