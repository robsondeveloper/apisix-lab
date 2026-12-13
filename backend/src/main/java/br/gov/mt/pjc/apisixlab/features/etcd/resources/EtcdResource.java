package br.gov.mt.pjc.apisixlab.features.etcd.resources;

import br.gov.mt.pjc.apisixlab.features.etcd.dtos.ItemEtcdDto;
import br.gov.mt.pjc.apisixlab.features.etcd.dtos.ListaEtcdDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ChaveEtcdDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.etcd.EtcdClient;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/etcd")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "etcd", description = "Leitura das chaves do APISIX no etcd (gateway HTTP/JSON da API v3)")
public class EtcdResource {

    private static final String PREFIXO_APISIX = "^/apisix(/[A-Za-z0-9._-]*)*$";
    private static final String MENSAGEM = "Use uma chave sob /apisix (ex.: /apisix/routes)";

    @Inject
    EtcdClient etcd;

    @Inject
    RegistroChamadas registro;

    @GET
    @Path("/chaves")
    @Operation(summary = "Chaves sob um prefixo (etcdctl get /apisix/routes --prefix --keys-only)")
    public ResultadoDto<ListaEtcdDto> chaves(@QueryParam("prefixo") @DefaultValue("/apisix/") @Pattern(regexp = PREFIXO_APISIX, message = MENSAGEM) String prefixo) {
        EtcdClient.Faixa faixa = etcd.porPrefixo(prefixo, true);
        return registro.resultado(new ListaEtcdDto(prefixo, faixa.revisao(),
                faixa.chaves().stream().map(c -> new ItemEtcdDto(c.chave(), c.modRevision(), c.versao())).toList()));
    }

    @GET
    @Path("/chave")
    @Operation(summary = "Uma chave com o valor decodificado (etcdctl get /apisix/routes/lab-whoami)")
    public ResultadoDto<ChaveEtcdDto> chave(@QueryParam("chave") @NotBlank(message = "Informe a chave") @Pattern(regexp = PREFIXO_APISIX, message = MENSAGEM) String chave) {
        return registro.resultado(etcd.chave(chave));
    }
}
