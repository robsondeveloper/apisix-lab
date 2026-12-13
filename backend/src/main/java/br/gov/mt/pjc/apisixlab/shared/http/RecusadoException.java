package br.gov.mt.pjc.apisixlab.shared.http;

import lombok.Getter;

/** Um servidor do lab respondeu com erro (4xx/5xx). O manipulador de exceções traduz para o frontend. */
@Getter
public class RecusadoException extends RuntimeException {

    /** Nome amigável: "APISIX", "etcd", "Keycloak", "OPA". */
    private final String servico;
    private final int status;
    private final String caminho;

    public RecusadoException(String servico, int status, String mensagem, String caminho) {
        super(mensagem);
        this.servico = servico;
        this.status = status;
        this.caminho = caminho;
    }
}
