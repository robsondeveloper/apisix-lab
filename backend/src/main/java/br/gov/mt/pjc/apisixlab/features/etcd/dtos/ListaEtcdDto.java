package br.gov.mt.pjc.apisixlab.features.etcd.dtos;

import java.util.List;

/** Chaves sob um prefixo e a revisão atual do cluster. */
public record ListaEtcdDto(String prefixo, long revisao, List<ItemEtcdDto> chaves) {
}
