package br.gov.mt.pjc.apisixlab.shared.prometheus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lê o formato texto do Prometheus (exposition format 0.0.4): {@code nome{rotulo="valor",...} numero}.
 * Comentários (# HELP, # TYPE) e linhas vazias são ignorados.
 */
public final class PrometheusParser {

    private PrometheusParser() {
    }

    public record Amostra(String nome, Map<String, String> rotulos, double valor) {
        public String rotulo(String chave) {
            return rotulos.getOrDefault(chave, "");
        }
    }

    public static List<Amostra> ler(String texto) {
        List<Amostra> amostras = new ArrayList<>();
        if (texto == null) {
            return amostras;
        }
        for (String linha : texto.split("\n")) {
            Amostra amostra = linha(linha.strip());
            if (amostra != null) {
                amostras.add(amostra);
            }
        }
        return amostras;
    }

    static Amostra linha(String linha) {
        if (linha.isEmpty() || linha.startsWith("#")) {
            return null;
        }
        int chave = linha.indexOf('{');
        int espaco;
        String nome;
        Map<String, String> rotulos;
        if (chave >= 0 && chave < linha.indexOf(' ') || chave >= 0 && linha.indexOf(' ') < 0) {
            nome = linha.substring(0, chave);
            int fim = fimDosRotulos(linha, chave + 1);
            if (fim < 0) {
                return null;
            }
            rotulos = rotulos(linha.substring(chave + 1, fim));
            espaco = fim + 1;
        } else {
            espaco = linha.indexOf(' ');
            if (espaco < 0) {
                return null;
            }
            nome = linha.substring(0, espaco);
            rotulos = Collections.emptyMap();
        }
        String[] resto = linha.substring(espaco).strip().split("\\s+");
        if (resto.length == 0 || resto[0].isEmpty()) {
            return null;
        }
        try {
            return new Amostra(nome, rotulos, valor(resto[0]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double valor(String texto) {
        return switch (texto) {
            case "+Inf" -> Double.POSITIVE_INFINITY;
            case "-Inf" -> Double.NEGATIVE_INFINITY;
            case "NaN" -> Double.NaN;
            default -> Double.parseDouble(texto);
        };
    }

    /** Posição do '}' que fecha os rótulos, respeitando aspas e escapes. */
    private static int fimDosRotulos(String linha, int inicio) {
        boolean aspas = false;
        for (int i = inicio; i < linha.length(); i++) {
            char c = linha.charAt(i);
            if (aspas && c == '\\') {
                i++;
            } else if (c == '"') {
                aspas = !aspas;
            } else if (c == '}' && !aspas) {
                return i;
            }
        }
        return -1;
    }

    private static Map<String, String> rotulos(String texto) {
        Map<String, String> rotulos = new LinkedHashMap<>();
        int i = 0;
        while (i < texto.length()) {
            int igual = texto.indexOf('=', i);
            if (igual < 0) {
                break;
            }
            String chave = texto.substring(i, igual).strip();
            if (chave.startsWith(",")) {
                chave = chave.substring(1).strip();
            }
            int abre = texto.indexOf('"', igual);
            StringBuilder valor = new StringBuilder();
            int j = abre + 1;
            while (j < texto.length() && texto.charAt(j) != '"') {
                char c = texto.charAt(j);
                if (c == '\\' && j + 1 < texto.length()) {
                    char proximo = texto.charAt(++j);
                    valor.append(proximo == 'n' ? '\n' : proximo);
                } else {
                    valor.append(c);
                }
                j++;
            }
            rotulos.put(chave, valor.toString());
            i = j + 1;
        }
        return rotulos;
    }
}
