package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import java.util.List;

/** Um consumer e os plugins de autenticação que ele tem. */
public record ConsumerResumoDto(String username, List<String> plugins) {
}
