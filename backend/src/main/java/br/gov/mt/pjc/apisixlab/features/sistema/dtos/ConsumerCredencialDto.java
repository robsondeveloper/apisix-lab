package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

import java.util.List;

/** Consumer do APISIX e a credencial de estudo (em claro só aqui; no etcd ela está cifrada). */
public record ConsumerCredencialDto(String username, List<String> plugins, String credencial) {
}
