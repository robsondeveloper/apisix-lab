package br.gov.mt.pjc.apisixlab.shared.util;

import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Monta a linha de comando equivalente a uma chamada, com endereços do HOST para o aluno colar e repetir:
 *
 * <ul>
 *   <li>Admin API → {@code curl} em {@code localhost:39180} com {@code -H "X-API-KEY: $APISIX_ADMIN_KEY"};</li>
 *   <li>gateway → {@code curl -i} em {@code localhost:39080} (o {@code -i} mostra os cabeçalhos de resposta);</li>
 *   <li>Control API e OPA (só na rede interna) → {@code curl} num container descartável na rede do compose;</li>
 *   <li>etcd → {@code docker exec -it apisix-lab-etcd etcdctl ...};</li>
 *   <li>Valkey → {@code docker exec -it apisix-lab-valkey valkey-cli ...}.</li>
 * </ul>
 *
 * Valores sensíveis do corpo saem mascarados, como no resto do terminal.
 */
public final class CliUtils {

    private CliUtils() {
    }

    /** "curl -s [-X METODO] <url> [-H ...] [-d 'json']" para chamadas com corpo JSON ou sem corpo. */
    public static String curl(String metodo, String url, List<String> cabecalhos, JsonNode corpoJson) {
        return curl("curl -s", metodo, url, cabecalhos, corpoJson);
    }

    /** "curl -i ..." pelo gateway: o -i mostra status e cabeçalhos (X-RateLimit-*, X-Request-Id). */
    public static String curlGateway(String metodo, String caminho, Map<String, String> cabecalhos, String corpo) {
        StringBuilder linha = new StringBuilder("curl -i");
        if (!"GET".equals(metodo)) {
            linha.append(" -X ").append(metodo);
        }
        linha.append(' ').append(delimitarUrl(Lab.GATEWAY_HOST + caminho));
        cabecalhos.forEach((nome, valor) -> linha.append(" -H ").append(cabecalhoComVariavel(nome + ": " + valor)));
        if (corpo != null && !corpo.isEmpty()) {
            linha.append(" -d ").append(delimitar(corpo));
        }
        return linha.toString();
    }

    /** Admin API: "curl -s -X PUT http://localhost:39180/apisix/admin/... -H "X-API-KEY: $APISIX_ADMIN_KEY" -d '...'". */
    public static String curlAdmin(String metodo, String caminho, JsonNode corpoJson) {
        return curl("curl -s", metodo, Lab.ADMIN_HOST + caminho, List.of(Lab.CABECALHO_ADMIN_CLI), corpoJson);
    }

    /** Endereço só da rede interna (Control API, OPA): curl num container descartável na rede do compose. */
    public static String curlInterno(String metodo, String url, JsonNode corpoJson) {
        return curl(Lab.CURL_INTERNO + " -s", metodo, url, List.of(), corpoJson);
    }

    /** Endereço só da rede interna com corpo de texto (política Rego). */
    public static String curlInternoTexto(String metodo, String url, String tipoConteudo, String texto) {
        return Lab.CURL_INTERNO + " -s -X " + metodo + " " + delimitarUrl(url) + " -H " + delimitarDuplo("Content-Type: " + tipoConteudo)
                + " --data-binary " + ansiC(texto);
    }

    /** "docker exec -it apisix-lab-etcd etcdctl get <chave> [--prefix] [--keys-only]". */
    public static String etcdctl(String chave, boolean prefixo, boolean soChaves) {
        return "docker exec -it " + Lab.CONTAINER_ETCD + " etcdctl get " + delimitar(chave)
                + (prefixo ? " --prefix" : "") + (soChaves ? " --keys-only" : "");
    }

    /** "docker exec -it apisix-lab-valkey valkey-cli <args>". */
    public static String valkeyCli(String... argumentos) {
        List<String> partes = new ArrayList<>();
        partes.add("docker exec -it " + Lab.CONTAINER_VALKEY + " valkey-cli");
        for (String argumento : argumentos) {
            partes.add(argumento.startsWith("--") ? argumento : delimitar(argumento));
        }
        return String.join(" ", partes);
    }

    private static String curl(String inicio, String metodo, String url, List<String> cabecalhos, JsonNode corpoJson) {
        StringBuilder linha = new StringBuilder(inicio);
        if (!"GET".equals(metodo)) {
            linha.append(" -X ").append(metodo);
        }
        linha.append(' ').append(delimitarUrl(MascaraUtils.mascararUrl(url)));
        cabecalhos.forEach(cabecalho -> linha.append(" -H ").append(cabecalhoComVariavel(cabecalho)));
        if (corpoJson != null && !corpoJson.isMissingNode()) {
            linha.append(" -H \"Content-Type: application/json\" -d ")
                    .append(delimitar(MascaraUtils.mascarar(corpoJson).toString()));
        }
        return linha.toString();
    }

    /**
     * "curl -s -X PUT <url> -H 'Content-Type: text/plain' --data-binary $'...'" para corpos de texto com
     * várias linhas. O {@code $'...'} do bash/zsh preserva as quebras de linha.
     */
    public static String curlTexto(String metodo, String url, String tipoConteudo, String texto) {
        return "curl -s -X " + metodo + " " + delimitarUrl(url) + " -H " + delimitarDuplo("Content-Type: " + tipoConteudo)
                + " --data-binary " + ansiC(texto);
    }

    /**
     * Cabeçalho entre aspas duplas. Se ele usa uma das variáveis do lab ($TOKEN, $APISIX_ADMIN_KEY,
     * $KC_ADMIN_TOKEN), o $ fica sem escape para o shell expandir; qualquer outro $ é escapado.
     */
    public static String cabecalhoComVariavel(String cabecalho) {
        String escapado = delimitarDuplo(cabecalho);
        for (String variavel : new String[]{"TOKEN", Lab.VARIAVEL_ADMIN_KEY, "KC_ADMIN_TOKEN"}) {
            escapado = escapado.replace("\\$" + variavel, "$" + variavel);
        }
        return escapado;
    }

    /** Valor como argumento de shell: aspas simples quando há espaço, aspas, $, {, }, ; ou \. */
    public static String delimitar(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "''";
        }
        if (valor.contains("\n")) {
            return ansiC(valor);
        }
        boolean precisa = valor.chars().anyMatch(c -> Character.isWhitespace(c) || c == '"' || c == '\''
                || c == '$' || c == '{' || c == '}' || c == ';' || c == '\\' || c == '&' || c == '|'
                || c == '<' || c == '>' || c == '(' || c == ')' || c == '*' || c == '?' || c == '[' || c == ']'
                || c == '#' || c == '!' || c == '`');
        if (!precisa) {
            return valor;
        }
        return "'" + valor.replace("'", "'\\''") + "'";
    }

    /** URL entre aspas simples quando tem query string (o ? e o &amp; são especiais no shell). */
    public static String delimitarUrl(String url) {
        return url.contains("?") || url.contains("&") ? "'" + url.replace("'", "'\\''") + "'" : url;
    }

    /** Valor entre aspas duplas (cabeçalhos HTTP: "Content-Type: text/plain"). */
    public static String delimitarDuplo(String valor) {
        return "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\"";
    }

    /** Texto no formato $'...' do bash/zsh: \n, \t, \\ e \' escapados. */
    public static String ansiC(String texto) {
        StringBuilder saida = new StringBuilder("$'");
        for (char c : texto.toCharArray()) {
            switch (c) {
                case '\\' -> saida.append("\\\\");
                case '\'' -> saida.append("\\'");
                case '\n' -> saida.append("\\n");
                case '\t' -> saida.append("\\t");
                case '\r' -> {
                }
                default -> saida.append(c);
            }
        }
        return saida.append('\'').toString();
    }
}
