package br.gov.mt.pjc.apisixlab.shared.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Quem é o cliente de uma requisição pelo gateway, lido dos cabeçalhos, e a versão dos cabeçalhos que vai
 * para a CLI equivalente (JWTs viram {@code $TOKEN}: o aluno copia o token da tela para a variável).
 */
public final class IdentidadeUtils {

    private IdentidadeUtils() {
    }

    public static String descrever(JsonMapper json, Map<String, String> cabecalhos) {
        for (Map.Entry<String, String> cabecalho : cabecalhos.entrySet()) {
            String nome = cabecalho.getKey().toLowerCase(Locale.ROOT);
            String valor = cabecalho.getValue();
            if (nome.equals("apikey")) {
                return "cliente com apikey " + MascaraUtils.mascarar(valor);
            }
            if (nome.equals("authorization") && valor.regionMatches(true, 0, "Basic ", 0, 6)) {
                String usuario = basicUsuario(valor.substring(6).trim());
                return "basic " + (usuario == null ? "?" : usuario);
            }
            if (nome.equals("authorization") && valor.regionMatches(true, 0, "Bearer ", 0, 7)) {
                JsonNode payload = JwtUtils.parte(json, valor.substring(7).trim(), 1);
                String quem = payload.path("preferred_username").asString(payload.path("sub").asString("?"));
                return quem + " (token " + payload.path("iss").asString("HS256").replaceFirst(".*/realms/", "do realm ") + ")";
            }
        }
        return "cliente anônimo";
    }

    /** Cópia dos cabeçalhos com "Bearer eyJ..." → "Bearer $TOKEN". */
    public static Map<String, String> paraCli(Map<String, String> cabecalhos) {
        Map<String, String> copia = new LinkedHashMap<>();
        cabecalhos.forEach((nome, valor) -> copia.put(nome,
                nome.equalsIgnoreCase("authorization") && MascaraUtils.pareceJwt(valor.replaceFirst("(?i)^Bearer\\s+", ""))
                        ? "Bearer $TOKEN" : valor));
        return copia;
    }

    private static String basicUsuario(String base64) {
        try {
            String texto = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
            int doisPontos = texto.indexOf(':');
            return doisPontos < 0 ? texto : texto.substring(0, doisPontos);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
