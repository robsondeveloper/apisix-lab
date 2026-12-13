package br.gov.mt.pjc.apisixlab.features.canary.resources;

import br.gov.mt.pjc.apisixlab.features.canary.dtos.CanaryRequestDto;
import br.gov.mt.pjc.apisixlab.features.canary.dtos.EstadoCanaryDto;
import br.gov.mt.pjc.apisixlab.features.canary.services.CanaryService;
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

@Path("/canary")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Canary", description = "Módulo 8: traffic-split por peso e por cabeçalho, blue-green e proxy-mirror")
public class CanaryResource {

    @Inject
    CanaryService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Modo de tráfego da rota lab-canary")
    public ResultadoDto<EstadoCanaryDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Operation(summary = "Trocar o modo de tráfego (PUT /apisix/admin/routes/lab-canary)")
    public ResultadoDto<EstadoCanaryDto> configurar(@Valid @NotNull(message = "Envie o modo") CanaryRequestDto pedido) {
        return registro.resultado(service.configurar(pedido));
    }
}
