package br.gov.mt.pjc.apisixlab.shared.constants;

/** Expressões regulares usadas na validação das entradas. */
public final class Padroes {

    private Padroes() {
    }

    /** Id de objeto do APISIX criado pelo lab: "lab-produtos", "teste-rota". */
    public static final String ID_LAB = "^(lab|teste)-[a-z0-9-]{1,50}$";
    public static final String MENSAGEM_ID_LAB = "Use um id que comece com lab- ou teste- (minúsculas, números e -)";
    /** Caminho de uma requisição pelo gateway: "/whoami/", "/httpbin/delay/3?x=1". */
    public static final String CAMINHO = "^/[A-Za-z0-9._~!$&'()*+,;=:@%/?-]{0,300}$";
    public static final String MENSAGEM_CAMINHO = "Caminho inválido: comece com / (ex.: /whoami/)";
    /** uri de rota do APISIX: "/produtos/*", "/loja". */
    public static final String URI_ROTA = "^/[A-Za-z0-9._~/-]{0,100}\\*?$";
    public static final String MENSAGEM_URI_ROTA = "uri inválida: comece com / e use * só no fim (ex.: /produtos/*)";
    /** Método HTTP. */
    public static final String METODO = "^(GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS)$";
    public static final String MENSAGEM_METODO = "Método inválido: GET, POST, PUT, PATCH, DELETE, HEAD ou OPTIONS";
    /** Persona do lab. */
    public static final String PERSONA = "^(ana|bruno|carla)$";
    public static final String MENSAGEM_PERSONA = "Use uma persona do lab: ana, bruno ou carla";
    /** Nome de cabeçalho HTTP: "X-Loja". */
    public static final String CABECALHO = "^[A-Za-z0-9-]{1,60}$";
    public static final String MENSAGEM_CABECALHO = "Nome de cabeçalho inválido (letras, números e -)";
    /** Host opcional de rota: "loja.local". */
    public static final String HOST = "^([a-z0-9-]{1,63}\\.)*[a-z0-9-]{1,63}$";
    public static final String MENSAGEM_HOST = "Host inválido (ex.: loja.local)";
    /** Nome de plugin: "limit-count". */
    public static final String PLUGIN = "^[a-z0-9-]{2,40}$";
    public static final String MENSAGEM_PLUGIN = "Nome de plugin inválido (ex.: limit-count)";
}
