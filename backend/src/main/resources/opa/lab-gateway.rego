# Política da loja aplicada NO GATEWAY (a mesma ideia do opa-lab, agora na borda).
#
# O plugin "opa" do APISIX envia, a cada requisição da rota lab-opa:
#   input.type            "http"
#   input.request         method, path, headers (em minúsculas), query, host, scheme, port
#   input.var             remote_addr, server_port, timestamp...
#   input.route           a rota inteira (with_route: true)
# e espera um objeto com "allow" (obrigatório), "reason", "status_code" e "headers".
#
# O token já chega validado: o plugin openid-connect (prioridade 2599) roda ANTES do opa (2001)
# e recusa assinatura, emissor ou validade inválidos. Aqui só lemos os papéis do payload.
package lab.gateway

import rego.v1

default allow := false

# Quem pode fazer o quê (papéis do realm "lab" no Keycloak)
permitidos := {
	"cliente": {"GET"},
	"vendedor": {"GET", "POST"},
	"gerente": {"GET", "POST", "PUT", "DELETE"},
}

token := substring(input.request.headers.authorization, 7, -1) if {
	startswith(input.request.headers.authorization, "Bearer ")
}

claims := io.jwt.decode(token)[1]

usuario := object.get(claims, "preferred_username", "anônimo")

papeis := {p | some p in object.get(object.get(claims, "realm_access", {}), "roles", []); permitidos[p]}

metodo := input.request.method

# "/opa/pedidos/1" → ["opa", "pedidos", "1"]: o recurso é o segundo pedaço
partes := [p | some p in split(input.request.path, "/"); p != ""]

default recurso := "/"

recurso := partes[1] if count(partes) > 1

allow if {
	some papel in papeis
	metodo in permitidos[papel]
}

# Quando nega, o APISIX devolve status_code (403) com "reason" no corpo e "headers" na resposta
reason := sprintf("%s (%s) não pode %s em %s: só %s", [
	usuario,
	concat(", ", papeis),
	metodo,
	recurso,
	concat(", ", sort([m | some papel in papeis; some m in permitidos[papel]])),
]) if {
	not allow
	count(papeis) > 0
}

reason := sprintf("%s não tem papel da loja (cliente, vendedor ou gerente)", [usuario]) if {
	not allow
	count(papeis) == 0
}

status_code := 403 if not allow

# Quando permite, estes cabeçalhos vão ao upstream (send_headers_upstream no plugin)
headers := {
	"X-Usuario": usuario,
	"X-Papeis": concat(",", papeis),
}
