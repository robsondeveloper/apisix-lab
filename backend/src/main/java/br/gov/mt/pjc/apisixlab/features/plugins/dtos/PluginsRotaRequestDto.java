package br.gov.mt.pjc.apisixlab.features.plugins.dtos;

import jakarta.validation.Valid;

/** Plugins da rota lab-plugins. */
public record PluginsRotaRequestDto(@Valid CabecalhoDto cabecalhoUpstream, @Valid CabecalhoDto cabecalhoResposta, boolean cors,
                                    boolean usarPluginConfig) {
}
