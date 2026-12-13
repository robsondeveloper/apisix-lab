package br.gov.mt.pjc.apisixlab.shared.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Uma chamada feita pelo backend durante a requisição: HTTP à Admin API, à Control API, ao gateway, ao
 * etcd, ao Keycloak ou ao OPA, um comando ao Valkey, ou algo que o APISIX enviou ao backend (http-logger,
 * proxy-mirror). É o que o terminal do frontend mostra.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChamadaDto {
    public static final String ALVO_ADMIN = "APISIX_ADMIN";
    public static final String ALVO_CONTROL = "APISIX_CONTROL";
    public static final String ALVO_GATEWAY = "GATEWAY";
    public static final String ALVO_ETCD = "ETCD";
    public static final String ALVO_VALKEY = "VALKEY";
    public static final String ALVO_KEYCLOAK = "KEYCLOAK";
    public static final String ALVO_OPA = "OPA";
    public static final String ALVO_PROMETHEUS = "PROMETHEUS";
    public static final String ALVO_EVENTO = "EVENTO";

    private String alvo;
    /** Equivalente na CLI (curl, etcdctl, valkey-cli), com endereços do host ou docker exec. */
    private String cli;
    /** Verbo HTTP, comando do Valkey (SCAN, GET, TTL) ou EVENTO. */
    private String metodo;
    /** Caminho + query no servidor, argumentos do comando ou o que o APISIX enviou. */
    private String caminho;
    /** Status HTTP ou null (Valkey). */
    private Integer status;
    private double duracaoMs;
    private String identidade;
    private List<String> cabecalhos;
    /** Enviado (mascarado e truncado). */
    private String corpo;
    /** Recebido (mascarado e truncado). */
    private String resposta;
    private String erro;
}
