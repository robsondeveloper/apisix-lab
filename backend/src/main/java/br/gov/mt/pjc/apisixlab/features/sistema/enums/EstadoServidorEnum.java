package br.gov.mt.pjc.apisixlab.features.sistema.enums;

import lombok.Getter;

@Getter
public enum EstadoServidorEnum {
    ATIVO("APISIX e etcd no ar, com os objetos do lab"),
    DEGRADADO("APISIX no ar, mas sem os objetos do lab ou com alguma dependência fora"),
    INDISPONIVEL("A Admin API do APISIX não respondeu");

    private final String descricao;

    EstadoServidorEnum(String descricao) {
        this.descricao = descricao;
    }
}
