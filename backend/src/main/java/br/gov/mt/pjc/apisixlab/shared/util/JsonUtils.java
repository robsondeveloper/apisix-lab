package br.gov.mt.pjc.apisixlab.shared.util;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Leitura tolerante das respostas da Admin API, do etcd, do Keycloak e do OPA: campos ausentes ou nulos
 * viram {@code null}/padrão, sem exceções.
 */
public final class JsonUtils {

    private JsonUtils() {
    }

    public static String texto(JsonNode no, String campo) {
        JsonNode valor = no.path(campo);
        if (valor.isMissingNode() || valor.isNull() || valor.isContainer()) {
            return null;
        }
        return valor.asString();
    }

    public static long numero(JsonNode no, String campo, long padrao) {
        JsonNode valor = no.path(campo);
        if (valor.isNumber()) {
            return valor.asLong();
        }
        if (valor.isString()) {
            try {
                return Long.parseLong(valor.asString().trim());
            } catch (NumberFormatException e) {
                return padrao;
            }
        }
        return padrao;
    }

    public static boolean logico(JsonNode no, String campo) {
        JsonNode valor = no.path(campo);
        return valor.isBoolean() && valor.asBoolean();
    }

    /** Lista de textos a partir de um array JSON ou de um texto separado por vírgulas. */
    public static List<String> textos(JsonNode no, String campo) {
        JsonNode valor = no.path(campo);
        List<String> lista = new ArrayList<>();
        if (valor.isArray()) {
            for (JsonNode item : valor.values()) {
                if (!item.isNull() && !item.isContainer()) {
                    lista.add(item.asString());
                }
            }
        } else if (valor.isString() && !valor.asString().isBlank()) {
            Arrays.stream(valor.asString().split(","))
                    .map(String::trim)
                    .filter(parte -> !parte.isEmpty())
                    .forEach(lista::add);
        }
        return lista;
    }

    /** Objeto JSON plano → mapa de textos (valores não textuais viram JSON). */
    public static Map<String, String> mapa(JsonNode no) {
        Map<String, String> mapa = new LinkedHashMap<>();
        if (no.isObject()) {
            for (Map.Entry<String, JsonNode> campo : no.properties()) {
                JsonNode valor = campo.getValue();
                mapa.put(campo.getKey(), valor.isValueNode() ? valor.asString() : valor.toString());
            }
        }
        return mapa;
    }

    /**
     * Data: texto ISO-8601 ("2026-12-10T19:39:13.95Z"), segundos Unix ou milissegundos Unix (número).
     * Valores vazios ou zero viram null.
     */
    public static Instant instante(JsonNode no, String campo) {
        JsonNode valor = no.path(campo);
        if (valor.isNumber()) {
            long numero = valor.asLong();
            if (numero <= 0) {
                return null;
            }
            // Milissegundos ou segundos (claims de JWT)
            return numero > 100_000_000_000L ? Instant.ofEpochMilli(numero) : Instant.ofEpochSecond(numero);
        }
        if (valor.isString()) {
            String texto = valor.asString().trim();
            if (texto.isEmpty()) {
                return null;
            }
            try {
                return Instant.parse(texto);
            } catch (DateTimeParseException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * true quando tudo o que está em {@code desejado} aparece igual em {@code atual} (objetos comparados campo a
     * campo, recursivamente; listas e valores comparados inteiros). Campos extras em {@code atual} (create_time,
     * padrões preenchidos pelo APISIX) não importam. Valores que o APISIX cifra no etcd ({@code $ENC$...})
     * não podem ser comparados com o texto original e contam como iguais.
     */
    public static boolean contem(JsonNode atual, JsonNode desejado) {
        if (desejado == null || desejado.isMissingNode()) {
            return true;
        }
        if (atual == null || atual.isMissingNode()) {
            return false;
        }
        if (desejado.isObject()) {
            if (!atual.isObject()) {
                return false;
            }
            for (Map.Entry<String, JsonNode> campo : desejado.properties()) {
                if (!contem(atual.path(campo.getKey()), campo.getValue())) {
                    return false;
                }
            }
            return true;
        }
        if (atual.isString() && atual.asString().startsWith("$ENC$")) {
            return true;
        }
        if (desejado.isNumber() && atual.isNumber()) {
            return desejado.decimalValue().compareTo(atual.decimalValue()) == 0;
        }
        return desejado.equals(atual);
    }

    /** Nomes dos campos de um objeto JSON, em ordem alfabética (plugins de uma rota). */
    public static List<String> nomes(JsonNode no) {
        List<String> lista = new ArrayList<>(no.isObject() ? no.propertyNames() : List.of());
        lista.sort(String::compareTo);
        return lista;
    }
}
