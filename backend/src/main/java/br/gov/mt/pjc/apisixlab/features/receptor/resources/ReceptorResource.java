package br.gov.mt.pjc.apisixlab.features.receptor.resources;

import br.gov.mt.pjc.apisixlab.features.receptor.dtos.EventoReceptorDto;
import br.gov.mt.pjc.apisixlab.features.receptor.dtos.RecebidosDto;
import br.gov.mt.pjc.apisixlab.features.receptor.services.ReceptorService;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import io.smallrye.mutiny.Multi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.reactive.RestStreamElementType;

/**
 * O que o APISIX consome (destino do http-logger e do proxy-mirror) e o SSE que repassa tudo ao navegador.
 * Os receptores respondem sem envelope: o APISIX descarta a resposta.
 */
@Path("/receptor")
@ApplicationScoped
@Tag(name = "APISIX → backend", description = "Receptor do http-logger e do proxy-mirror, e o SSE com o que chegou")
public class ReceptorResource {

    @Inject
    ReceptorService receptor;

    @Inject
    RegistroChamadas registro;

    @POST
    @Path("/logs")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Receber um lote do http-logger (array JSON)")
    public Response logs(String corpo) {
        receptor.receberLogs(corpo == null ? "[]" : corpo);
        return Response.ok().build();
    }

    @GET
    @Path("/espelho{caminho: (/.*)?}")
    @Operation(summary = "Receber uma cópia do proxy-mirror (GET)")
    public Response espelhoGet(@PathParam("caminho") String caminho, @Context HttpHeaders cabecalhos, @Context UriInfo uri) {
        return espelho("GET", uri, cabecalhos, null);
    }

    @POST
    @Path("/espelho{caminho: (/.*)?}")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Receber uma cópia do proxy-mirror (POST)")
    public Response espelhoPost(@PathParam("caminho") String caminho, @Context HttpHeaders cabecalhos, @Context UriInfo uri, String corpo) {
        return espelho("POST", uri, cabecalhos, corpo);
    }

    @PUT
    @Path("/espelho{caminho: (/.*)?}")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Receber uma cópia do proxy-mirror (PUT)")
    public Response espelhoPut(@PathParam("caminho") String caminho, @Context HttpHeaders cabecalhos, @Context UriInfo uri, String corpo) {
        return espelho("PUT", uri, cabecalhos, corpo);
    }

    @PATCH
    @Path("/espelho{caminho: (/.*)?}")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Receber uma cópia do proxy-mirror (PATCH)")
    public Response espelhoPatch(@PathParam("caminho") String caminho, @Context HttpHeaders cabecalhos, @Context UriInfo uri, String corpo) {
        return espelho("PATCH", uri, cabecalhos, corpo);
    }

    @DELETE
    @Path("/espelho{caminho: (/.*)?}")
    @Operation(summary = "Receber uma cópia do proxy-mirror (DELETE)")
    public Response espelhoDelete(@PathParam("caminho") String caminho, @Context HttpHeaders cabecalhos, @Context UriInfo uri) {
        return espelho("DELETE", uri, cabecalhos, null);
    }

    @GET
    @Path("/eventos")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    @Operation(summary = "Fluxo SSE com os logs e as cópias recebidas (curl -sN http://localhost:28480/v1/receptor/eventos)")
    public Multi<EventoReceptorDto> eventos() {
        return receptor.fluxo();
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Últimos 500 logs e últimas 500 cópias recebidas")
    public ResultadoDto<RecebidosDto> recebidos() {
        return registro.resultado(receptor.recebidos());
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Esvaziar as listas do receptor")
    public ResultadoDto<RecebidosDto> limpar() {
        receptor.limpar();
        return registro.resultado(receptor.recebidos());
    }

    private Response espelho(String metodo, UriInfo uri, HttpHeaders cabecalhos, String corpo) {
        String caminho = uri.getRequestUri().getRawPath().replaceFirst("^/v1/receptor/espelho", "");
        String consulta = uri.getRequestUri().getRawQuery();
        receptor.receberEspelho(metodo, (caminho.isEmpty() ? "/" : caminho) + (consulta == null ? "" : "?" + consulta),
                ReceptorService.minusculos(cabecalhos.getRequestHeaders()), corpo);
        return Response.ok().build();
    }
}
