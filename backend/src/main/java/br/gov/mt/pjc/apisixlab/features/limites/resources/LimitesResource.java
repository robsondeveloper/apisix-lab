package br.gov.mt.pjc.apisixlab.features.limites.resources;

import br.gov.mt.pjc.apisixlab.features.limites.dtos.ChaveValkeyDto;
import br.gov.mt.pjc.apisixlab.features.limites.dtos.EstadoLimitesDto;
import br.gov.mt.pjc.apisixlab.features.limites.dtos.LimitesRequestDto;
import br.gov.mt.pjc.apisixlab.features.limites.services.LimitesService;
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

import java.util.List;

@Path("/limites")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Limites", description = "Módulo 5: limit-count (local × redis), limit-req e limit-conn")
public class LimitesResource {

    @Inject
    LimitesService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Plugin de limite da rota lab-limites")
    public ResultadoDto<EstadoLimitesDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Operation(summary = "Trocar o plugin de limite (PUT /apisix/admin/routes/lab-limites)")
    public ResultadoDto<EstadoLimitesDto> configurar(@Valid @NotNull(message = "Envie a configuração") LimitesRequestDto pedido) {
        return registro.resultado(service.configurar(pedido));
    }

    @GET
    @Path("/valkey")
    @Operation(summary = "Contadores no Valkey (valkey-cli --scan --pattern 'plugin-limit-*')")
    public ResultadoDto<List<ChaveValkeyDto>> valkey() {
        return registro.resultado(service.chavesValkey());
    }
}
