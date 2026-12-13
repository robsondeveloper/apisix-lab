package br.gov.mt.pjc.apisixlab.shared.http;

import lombok.Getter;

/** Não houve resposta: serviço parado, endereço errado ou timeout. */
@Getter
public class DependenciaIndisponivelException extends RuntimeException {

    private final String servico;
    private final String url;
    private final boolean timeout;

    public DependenciaIndisponivelException(String servico, String url, boolean timeout, Throwable causa) {
        super((timeout ? "O " + servico + " não respondeu a tempo em " : "Não foi possível comunicar com o " + servico + " em ")
                + url + ". " + dica(servico), causa);
        this.servico = servico;
        this.url = url;
        this.timeout = timeout;
    }

    private static String dica(String servico) {
        return switch (servico) {
            case "APISIX" -> "Ele está em execução? (docker compose ps; docker compose start apisix)";
            case "etcd" -> "Ele está em execução? Sem etcd o APISIX continua servindo a última configuração, "
                    + "mas a Admin API não grava nada (docker compose start etcd).";
            case "Keycloak" -> "Ele está em execução? Ele leva uns 30 s para subir (docker compose ps; docker compose logs keycloak).";
            case "OPA" -> "Ele está em execução? (docker compose ps; docker compose start opa)";
            default -> "Ele está em execução? (docker compose ps)";
        };
    }
}
