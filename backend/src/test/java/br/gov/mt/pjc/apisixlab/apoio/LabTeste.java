package br.gov.mt.pjc.apisixlab.apoio;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

import java.time.Duration;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static io.restassured.RestAssured.given;

/**
 * Apoio dos testes de integração. Eles falam com o APISIX, o etcd, o Valkey, o Keycloak e o OPA de verdade, e
 * o APISIX manda logs e cópias espelhadas para backend:28480: rode-os na rede do compose com o alias "backend"
 * (o comando está no README), com o backend do compose parado.
 */
public final class LabTeste {

    private LabTeste() {
    }

    /** O preparar roda em segundo plano na subida: espera o lab ficar ATIVO (ou o prepara, se faltar algo). */
    public static void aguardarLabPronto() {
        aguardar("o lab ficar ATIVO", Duration.ofSeconds(120), () -> {
            JsonPath saude = given().get("/v1/sistema/saude").jsonPath();
            if ("DEGRADADO".equals(saude.getString("dados.estado"))) {
                given().contentType(ContentType.JSON).post("/v1/sistema/preparar");
            }
            return saude.getString("dados.estado");
        }, "ATIVO"::equals);
    }

    /**
     * A configuração chega aos workers do APISIX pelo watch do etcd em milissegundos, mas não no mesmo
     * instante do PUT: até 5 tentativas a cada 200 ms.
     */
    public static <T> T tentar(String oQue, Supplier<T> leitura, Predicate<T> pronto) {
        T valor = leitura.get();
        for (int i = 1; i < 5 && !pronto.test(valor); i++) {
            dormir(200);
            valor = leitura.get();
        }
        if (!pronto.test(valor)) {
            throw new AssertionError("Depois de 5 tentativas, ainda não: " + oQue + " (último valor: " + valor + ")");
        }
        return valor;
    }

    public static <T> T aguardar(String oQue, Duration limite, Supplier<T> leitura, Predicate<T> pronto) {
        long fim = System.nanoTime() + limite.toNanos();
        T valor = leitura.get();
        while (!pronto.test(valor)) {
            if (System.nanoTime() > fim) {
                throw new AssertionError("Tempo esgotado esperando " + oQue + " (último valor: " + valor + ")");
            }
            dormir(500);
            valor = leitura.get();
        }
        return valor;
    }

    /** Uma requisição pelo gateway, via backend. */
    public static JsonPath gateway(String metodo, String caminho, Map<String, String> cabecalhos) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("metodo", metodo, "caminho", caminho, "cabecalhos", cabecalhos))
                .post("/v1/gateway/requisicao").then().statusCode(200).extract().jsonPath();
    }

    public static int status(String metodo, String caminho, Map<String, String> cabecalhos) {
        return gateway(metodo, caminho, cabecalhos).getInt("dados.status");
    }

    public static JsonPath rajada(String caminho, int quantidade, Map<String, String> cabecalhos, boolean concorrentes) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("metodo", "GET", "caminho", caminho, "quantidade", quantidade, "cabecalhos", cabecalhos, "concorrentes", concorrentes))
                .post("/v1/gateway/rajada").then().statusCode(200).extract().jsonPath();
    }

    public static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
