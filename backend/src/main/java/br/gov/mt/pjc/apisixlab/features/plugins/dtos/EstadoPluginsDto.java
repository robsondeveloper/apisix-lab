package br.gov.mt.pjc.apisixlab.features.plugins.dtos;

import tools.jackson.databind.JsonNode;

import java.util.List;

/** Plugins disponíveis, os da rota lab-plugins, do plugin config lab-padrao e da global rule lab-plugins-global. */
public record EstadoPluginsDto(List<String> disponiveis, JsonNode rota, String pluginConfigId, JsonNode pluginConfig, JsonNode globalRule) {
}
