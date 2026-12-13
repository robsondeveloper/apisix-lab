package br.gov.mt.pjc.apisixlab.shared.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Esconde segredos antes de mostrá-los no terminal: admin key ({@code X-API-KEY}), chaves do key-auth
 * ({@code apikey}), JWTs (inclusive dentro do input enviado ao OPA e dos logs do http-logger), cabeçalhos
 * Authorization, senhas e segredos de client. Boa prática que vale para qualquer log.
 *
 * <p>Regra: os 4 primeiros caracteres + {@code ••••}; valores com menos de 8 caracteres viram só
 * {@code ••••}. Corpo e resposta são truncados em {@value #LIMITE_TEXTO} caracteres.
 */
public final class MascaraUtils {

    public static final int LIMITE_TEXTO = 4000;
    private static final int VISIVEIS = 4;
    private static final String PONTOS = "••••";

    /** Nomes de campos (JSON, formulário ou query string) cujo valor é sempre escondido. */
    private static final Set<String> CAMPOS_SENSIVEIS = Set.of(
            "token", "authorization", "senha", "password", "secret", "client_secret", "chave_privada",
            "access_token", "id_token", "refresh_token", "accesstoken", "admin_key", "x-api-key", "apikey", "private_key");

    /**
     * Plugins de autenticação cujo campo {@code key} é segredo. Fora deles, {@code key} é outra coisa (a chave
     * em base64 no corpo do etcd, a variável do limit-count, a chave do chash) e fica visível.
     */
    private static final Set<String> PLUGINS_COM_CHAVE_SECRETA = Set.of("key-auth");

    /** Valor já cifrado pelo APISIX (data_encryption): não é o segredo, fica como está. */
    private static final String PREFIXO_CIFRADO = "$ENC$";

    /** Tipos de credencial cujo campo {@code value} é segredo ({"type": "password", "value": "..."}). */
    private static final Set<String> TIPOS_COM_VALOR_SECRETO = Set.of("password", "secret");

    /** JWT compacto (JWS): cabeçalho e payload JSON em base64url começam com "eyJ". */
    private static final Pattern FORMATO_JWT = Pattern.compile("^eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]*$");
    private static final Pattern JWT_NO_TEXTO = Pattern.compile("eyJ[A-Za-z0-9_-]{4,}\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]*");

    private MascaraUtils() {
    }

    /** "eyJhbGciOiJSUzI1NiJ9..." → "eyJh••••"; valores curtos (menos de 8 caracteres) → "••••". */
    public static String mascarar(String valor) {
        if (valor == null || valor.isEmpty()) {
            return valor;
        }
        if (valor.length() < VISIVEIS * 2) {
            return PONTOS;
        }
        return valor.substring(0, VISIVEIS) + PONTOS;
    }

    public static boolean sensivel(String chave) {
        return chave != null && CAMPOS_SENSIVEIS.contains(chave.toLowerCase(Locale.ROOT));
    }

    public static boolean pareceJwt(String valor) {
        return valor != null && FORMATO_JWT.matcher(valor).matches();
    }

    /** Valor mascarado quando a chave é sensível ou o valor tem formato de JWT. */
    public static String mascararSeSensivel(String chave, String valor) {
        if (sensivel(chave) || pareceJwt(valor)) {
            return mascarar(valor);
        }
        return valor;
    }

    /** Troca qualquer JWT dentro de um texto livre ("Bearer eyJ...") pela versão mascarada. */
    public static String mascararJwtsNoTexto(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = JWT_NO_TEXTO.matcher(texto);
        StringBuilder saida = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(saida, Matcher.quoteReplacement(mascarar(m.group())));
        }
        m.appendTail(saida);
        return saida.toString();
    }

    /**
     * Cópia do JSON só com os JWTs mascarados (senhas continuam visíveis). Usado nos decision logs que a
     * tela mostra: o objetivo do módulo 8 é ver o que o próprio OPA apagou com system.log.mask.
     */
    public static JsonNode mascararSoJwts(JsonNode no) {
        JsonNode copia = no.deepCopy();
        mascararJwts(copia);
        return copia;
    }

    private static void mascararJwts(JsonNode no) {
        if (no instanceof ObjectNode objeto) {
            for (String nome : new ArrayList<>(objeto.propertyNames())) {
                JsonNode valor = objeto.get(nome);
                if (valor.isString() && JWT_NO_TEXTO.matcher(valor.asString()).find()) {
                    objeto.put(nome, mascararJwtsNoTexto(valor.asString()));
                } else {
                    mascararJwts(valor);
                }
            }
        } else if (no instanceof ArrayNode lista) {
            for (int i = 0; i < lista.size(); i++) {
                JsonNode item = lista.get(i);
                if (item.isString() && JWT_NO_TEXTO.matcher(item.asString()).find()) {
                    lista.set(i, lista.stringNode(mascararJwtsNoTexto(item.asString())));
                } else {
                    mascararJwts(item);
                }
            }
        }
    }

    /** Cópia do JSON com os campos sensíveis mascarados (o original não é alterado). */
    public static JsonNode mascarar(JsonNode no) {
        JsonNode copia = no.deepCopy();
        mascararNo(copia, null);
        return copia;
    }

    private static void mascararNo(JsonNode no, String pai) {
        if (no instanceof ObjectNode objeto) {
            boolean valorSecreto = objeto.path("type").isString()
                    && TIPOS_COM_VALOR_SECRETO.contains(objeto.path("type").asString().toLowerCase(Locale.ROOT));
            List<String> nomes = new ArrayList<>(objeto.propertyNames());
            for (String nome : nomes) {
                JsonNode valor = objeto.get(nome);
                boolean chaveSecreta = "key".equals(nome) && pai != null && PLUGINS_COM_CHAVE_SECRETA.contains(pai);
                if (valor.isString() && valor.asString().startsWith(PREFIXO_CIFRADO)) {
                    continue;
                }
                if (sensivel(nome) || chaveSecreta || (valorSecreto && "value".equals(nome))) {
                    mascararCampo(objeto, nome, valor);
                } else if (valor.isString() && pareceJwt(valor.asString())) {
                    objeto.put(nome, mascarar(valor.asString()));
                } else {
                    mascararNo(valor, nome);
                }
            }
        } else if (no instanceof ArrayNode lista) {
            for (int i = 0; i < lista.size(); i++) {
                JsonNode item = lista.get(i);
                if (item.isString() && pareceJwt(item.asString())) {
                    lista.set(i, lista.stringNode(mascarar(item.asString())));
                } else {
                    mascararNo(item, pai);
                }
            }
        }
    }

    private static void mascararCampo(ObjectNode objeto, String nome, JsonNode valor) {
        if (valor.isString()) {
            objeto.put(nome, mascararComEsquema(valor.asString()));
        } else if (valor instanceof ArrayNode lista) {
            ArrayNode mascarada = objeto.arrayNode();
            for (JsonNode item : lista.values()) {
                mascarada.add(item.isString() ? mascarar(item.asString()) : PONTOS);
            }
            objeto.set(nome, mascarada);
        } else if (!valor.isNull() && !valor.isMissingNode()) {
            objeto.put(nome, PONTOS);
        }
    }

    /**
     * Corpo {@code application/x-www-form-urlencoded} para leitura humana: valores decodificados e os
     * sensíveis mascarados ("grant_type=client_credentials&client_secret=lab-••••").
     */
    public static String mascararFormulario(String formulario) {
        if (formulario == null || formulario.isEmpty()) {
            return formulario;
        }
        List<String> partes = new ArrayList<>();
        for (String par : formulario.split("&")) {
            int igual = par.indexOf('=');
            String chave = decodificar(igual < 0 ? par : par.substring(0, igual));
            String valor = igual < 0 ? "" : decodificar(par.substring(igual + 1));
            partes.add(chave + "=" + mascararSeSensivel(chave, valor));
        }
        return String.join("&", partes);
    }

    /** Caminho com query string ("/callback?code=abc&state=x"), com os parâmetros sensíveis mascarados. */
    public static String mascararUrl(String url) {
        if (url == null) {
            return null;
        }
        int interrogacao = url.indexOf('?');
        if (interrogacao < 0) {
            return url;
        }
        StringBuilder saida = new StringBuilder(url.substring(0, interrogacao + 1));
        String[] pares = url.substring(interrogacao + 1).split("&");
        for (int i = 0; i < pares.length; i++) {
            String par = pares[i];
            int igual = par.indexOf('=');
            if (igual > 0 && (sensivel(decodificar(par.substring(0, igual)))
                    || pareceJwt(decodificar(par.substring(igual + 1))))) {
                par = par.substring(0, igual + 1) + mascarar(decodificar(par.substring(igual + 1)));
            }
            saida.append(i == 0 ? "" : "&").append(par);
        }
        return saida.toString();
    }

    /** "Bearer eyJhbGci..." → "Bearer eyJh••••"; sem esquema, mascara o valor inteiro. */
    public static String mascararComEsquema(String valor) {
        if (valor == null) {
            return null;
        }
        int espaco = valor.indexOf(' ');
        if (espaco > 0 && espaco < 12 && valor.substring(0, espaco).chars().allMatch(Character::isLetter)) {
            return valor.substring(0, espaco + 1) + mascarar(valor.substring(espaco + 1));
        }
        return mascarar(valor);
    }

    /** Cabeçalho para exibição: Authorization, X-API-KEY, apikey e Cookie mascarados; JWTs soltos também. */
    public static String mascararCabecalho(String nome, String valor) {
        String minusculo = nome.toLowerCase(Locale.ROOT);
        if (minusculo.equals("authorization")) {
            return mascararComEsquema(valor);
        }
        if (minusculo.equals("x-api-key") || minusculo.equals("apikey") || minusculo.equals("cookie") || minusculo.equals("set-cookie")) {
            return mascarar(valor);
        }
        return mascararJwtsNoTexto(valor);
    }

    /** Trunca em {@value #LIMITE_TEXTO} caracteres, com o sufixo "… (+N caracteres)". */
    public static String truncar(String texto) {
        if (texto == null || texto.length() <= LIMITE_TEXTO) {
            return texto;
        }
        return texto.substring(0, LIMITE_TEXTO) + "… (+" + (texto.length() - LIMITE_TEXTO) + " caracteres)";
    }

    private static String decodificar(String valor) {
        try {
            return URLDecoder.decode(valor, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return valor;
        }
    }
}
