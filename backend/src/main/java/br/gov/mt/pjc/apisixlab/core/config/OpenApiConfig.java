package br.gov.mt.pjc.apisixlab.core.config;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;

/**
 * Define o prefixo {@code /v1} para todos os recursos REST e os metadados do Swagger.
 * As chamadas mostradas no terminal usam os caminhos de cada servidor: {@code /apisix/admin/...} na Admin
 * API (porta 39180), o caminho pedido no gateway (porta 39080), {@code /v3/kv/range} no etcd e assim por diante.
 */
@ApplicationPath("/v1")
@OpenAPIDefinition(info = @Info(
        title = "APISIX Lab API",
        version = "1.0",
        description = "API didática para aprender o Apache APISIX: cada resposta mostra as chamadas feitas ao gateway, à Admin API, ao etcd, ao Valkey, ao Keycloak e ao OPA."))
public class OpenApiConfig extends Application {
}
