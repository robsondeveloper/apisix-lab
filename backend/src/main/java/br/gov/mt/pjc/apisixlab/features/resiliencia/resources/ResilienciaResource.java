package br.gov.mt.pjc.apisixlab.features.resiliencia.resources;

import br.gov.mt.pjc.apisixlab.features.resiliencia.dtos.EstadoResilienciaDto;
import br.gov.mt.pjc.apisixlab.features.resiliencia.dtos.ResilienciaRequestDto;
import br.gov.mt.pjc.apisixlab.features.resiliencia.services.ResilienciaService;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/resiliencia")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Resiliência", description = "Módulo 9: timeout, retries e api-breaker na rota lab-resiliencia")
public class ResilienciaResource {

    @Inject
    ResilienciaService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Timeout, retries e circuit breaker da rota lab-resiliencia")
    public ResultadoDto<EstadoResilienciaDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Operation(summary = "Trocar a configuração (PUT do upstream e da rota lab-resiliencia)")
    public ResultadoDto<EstadoResilienciaDto> configurar(@Valid @NotNull(message = "Envie a configuração") ResilienciaRequestDto pedido) {
        return registro.resultado(service.configurar(pedido));
    }
}
