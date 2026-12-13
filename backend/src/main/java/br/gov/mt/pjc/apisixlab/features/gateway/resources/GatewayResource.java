package br.gov.mt.pjc.apisixlab.features.gateway.resources;

import br.gov.mt.pjc.apisixlab.features.gateway.dtos.RajadaRequestDto;
import br.gov.mt.pjc.apisixlab.features.gateway.dtos.RequisicaoGatewayDto;
import br.gov.mt.pjc.apisixlab.features.gateway.services.GatewayService;
import br.gov.mt.pjc.apisixlab.shared.dtos.RajadaDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.RespostaGatewayDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/gateway")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Gateway", description = "Requisições de teste através do gateway (porta 39080), usadas por todas as telas")
public class GatewayResource {

    @Inject
    GatewayService service;

    @Inject
    RegistroChamadas registro;

    @POST
    @Path("/requisicao")
    @Operation(summary = "Uma requisição pelo gateway (curl -i http://localhost:39080<caminho>)")
    public ResultadoDto<RespostaGatewayDto> requisicao(@Valid @NotNull(message = "Envie a requisição") RequisicaoGatewayDto pedido) {
        return registro.resultado(service.enviar(pedido.metodo(), pedido.caminho(), pedido.cabecalhosOuVazio(), pedido.corpo()));
    }

    @POST
    @Path("/rajada")
    @Operation(summary = "Várias requisições iguais pelo gateway, com contagem por status e por nó (for i in $(seq 20); do curl ...; done)")
    public ResultadoDto<RajadaDto> rajada(@Valid @NotNull(message = "Envie a rajada") RajadaRequestDto pedido) {
        return registro.resultado(service.rajada(pedido.metodo(), pedido.caminho(), pedido.cabecalhosOuVazio(), pedido.quantidade(),
                pedido.concorrentes()));
    }
}
