package br.gov.mt.pjc.apisixlab.features.plugins.resources;

import br.gov.mt.pjc.apisixlab.features.plugins.dtos.EstadoPluginsDto;
import br.gov.mt.pjc.apisixlab.features.plugins.dtos.GlobalRequestDto;
import br.gov.mt.pjc.apisixlab.features.plugins.dtos.PluginsRotaRequestDto;
import br.gov.mt.pjc.apisixlab.features.plugins.services.PluginsService;
import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import tools.jackson.databind.JsonNode;

@Path("/plugins")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Plugins", description = "Módulo 4: proxy-rewrite, response-rewrite, cors, plugin config e global rule")
public class PluginsResource {

    @Inject
    PluginsService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Plugins disponíveis e os da rota lab-plugins (GET /apisix/admin/plugins/list)")
    public ResultadoDto<EstadoPluginsDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Path("/rota")
    @Operation(summary = "Plugins da rota lab-plugins (PUT /apisix/admin/routes/lab-plugins)")
    public ResultadoDto<EstadoPluginsDto> rota(@Valid @NotNull(message = "Envie os plugins") PluginsRotaRequestDto pedido) {
        return registro.resultado(service.configurarRota(pedido));
    }

    @PUT
    @Path("/global")
    @Operation(summary = "Ligar ou desligar a global rule lab-plugins-global (PUT/DELETE /apisix/admin/global_rules/lab-plugins-global)")
    public ResultadoDto<EstadoPluginsDto> global(@Valid @NotNull(message = "Envie a configuração") GlobalRequestDto pedido) {
        return registro.resultado(service.configurarGlobal(pedido));
    }

    @GET
    @Path("/schema/{nome}")
    @Operation(summary = "JSON Schema de um plugin (GET /apisix/admin/plugins/{nome})")
    public ResultadoDto<JsonNode> schema(@PathParam("nome") @Pattern(regexp = Padroes.PLUGIN, message = Padroes.MENSAGEM_PLUGIN) String nome) {
        return registro.resultado(service.schema(nome));
    }
}
