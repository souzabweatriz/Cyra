package br.com.cyra.backend;

import br.com.cyra.backend.model.*;
import br.com.cyra.backend.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class FluxosIntegracaoTests {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpServer PYTHON;
    static {
        try {
            PYTHON = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            PYTHON.createContext("/etl", exchange -> {
                assertThat(exchange.getRequestHeaders().getFirst("X-ETL-Key")).isEqualTo("chave-do-etl-para-teste-com-32-caracteres");
                var pedido = JSON.readTree(exchange.getRequestBody());
                var linhas = new ArrayList<Map<String,Object>>();
                for (var linha : pedido.get("linhas")) linhas.add(Map.of(
                    "codigo_cliente", linha.get("codigoCliente").asText(),
                    "nome_cliente", linha.get("nomeCliente").asText(),
                    "consultor", linha.get("consultor").asText(),
                    "segmento", linha.get("segmento").asText(),
                    "nivel_cliente", linha.get("nivelCliente").asText(),
                    "faturamento_anual", linha.get("faturamentoAnual").asDouble(),
                    "servicos_contratados", List.of("Cloud", "Backup"),
                    "data_contratacao", linha.get("dataContratacao").asText(),
                    "cidade", "Recife", "uf", "PE"));
                byte[] corpo = JSON.writeValueAsBytes(Map.of("linhas", linhas, "rejeitadas", List.of(),
                    "estatisticas", Map.of("resumo", Map.of("clientes", linhas.size(),
                    "recebidas", pedido.get("recebidas").asInt(), "invalidas", pedido.get("invalidas").asInt()))));
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, corpo.length);
                exchange.getResponseBody().write(corpo); exchange.close();
            });
            PYTHON.start();
        } catch (Exception erro) { throw new ExceptionInInitializerError(erro); }
    }
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("cyra.python.url", () -> "http://127.0.0.1:" + PYTHON.getAddress().getPort());
        registry.add("cyra.python.key", () -> "chave-do-etl-para-teste-com-32-caracteres");
    }
    @AfterAll static void encerrar() { PYTHON.stop(0); }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate banco;
    private String novoEmail() { return "teste-" + UUID.randomUUID() + "@cyra.com.br"; }
    private String cpfTeste() {
        StringBuilder cpf = new StringBuilder(String.format("%09d", Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L)));
        for (int digito = 9; digito <= 10; digito++) {
            int soma = 0;
            for (int i = 0; i < digito; i++) soma += (cpf.charAt(i) - '0') * (digito + 1 - i);
            int resto = 11 - soma % 11;
            cpf.append(resto >= 10 ? 0 : resto);
        }
        return cpf.toString();
    }
    private Map<String,String> cadastro(String email) { return Map.of("nome","Equipe Cyra","email",email,"senha","Senha1234",
        "dataNascimento","1995-05-12","cpf",cpfTeste(),"telefone","11999999999"); }
    private void registrar(String email) throws Exception {
        mvc.perform(post("/auth/register").contentType("application/json").content(json.writeValueAsBytes(cadastro(email))))
            .andExpect(status().isCreated()).andExpect(jsonPath("perfil").value("USER"))
            .andExpect(jsonPath("status").value("PENDENTE"))
            .andExpect(jsonPath("senha").doesNotExist()).andExpect(jsonPath("password").doesNotExist());
        banco.update("update usuarios set status='APROVADO' where email=?", email);
    }
    private String login(String email) throws Exception {
        var result = mvc.perform(post("/auth/login").contentType("application/json")
            .content(json.writeValueAsBytes(Map.of("email",email,"senha","Senha1234"))))
            .andExpect(status().isOk()).andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
    private Map<String,Object> cliente() {
        var linha = new LinkedHashMap<String,Object>();
        linha.put("codigoCliente","cli-1"); linha.put("nomeCliente","Cliente Exemplo");
        linha.put("consultor","maria da silva"); linha.put("segmento","ti"); linha.put("nivelCliente","a");
        linha.put("faturamentoAnual",1200); linha.put("servicosContratados","Cloud;Backup");
        linha.put("dataContratacao","2026-01-15"); linha.put("cidade","Recife"); linha.put("uf","pe");
        return linha;
    }
    private Map<String,Object> pedido(List<?> linhas) {
        return Map.of("arquivoNome","clientes.csv","recebidas",2,"linhas",linhas,
            "erros",List.of(Map.of("linha",3,"campo","Nome","tipo","Obrigatório","descricao","Nome vazio")),
            "originais",List.of(Map.of("codigo_cliente","cli-1","numero_linha",2),Map.of("codigo_cliente","cli-2","numero_linha",3)));
    }

    @Test void cadastroLoginESessao() throws Exception {
        String email = novoEmail(); registrar(email);
        assertThat(usuarios.findByEmail(email).orElseThrow().getPassword()).startsWith("$2").isNotEqualTo("Senha1234");
        mvc.perform(post("/auth/register").contentType("application/json").content(json.writeValueAsBytes(cadastro(email))))
            .andExpect(status().isConflict());
        mvc.perform(post("/auth/login").contentType("application/json").content(json.writeValueAsBytes(Map.of("email",email,"senha","errada"))))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/me").header("Authorization",login(email))).andExpect(status().isOk()).andExpect(jsonPath("email").value(email));
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard").header("Authorization","Bearer invalido")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/register").contentType("application/json").content("{\"nome\":\"\",\"email\":\"invalido\",\"senha\":\"123\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test void importarPersistirReabrirEIsolarPorUsuario() throws Exception {
        String email = novoEmail(); registrar(email); String token = login(email);
        var resposta = mvc.perform(post("/api/clientes/analisar").header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(pedido(List.of(cliente())))))
            .andExpect(status().isOk()).andExpect(jsonPath("estatisticas.resumo.clientes").value(1))
            .andExpect(jsonPath("linhas[0].consultor").value("Maria da Silva"))
            .andExpect(jsonPath("linhas[0].segmento").value("Tecnologia")).andReturn();
        long id = json.readTree(resposta.getResponse().getContentAsString()).get("id").asLong();
        assertThat(banco.queryForObject("select count(*) from cyra_clientes_processados where lote_id=?",Integer.class,id)).isEqualTo(1);
        mvc.perform(get("/api/dashboard").header("Authorization",login(email)))
            .andExpect(status().isOk()).andExpect(jsonPath("id").value(id)).andExpect(jsonPath("erros[0].linha").value(3))
            .andExpect(jsonPath("originais.length()").value(2));
        mvc.perform(get("/api/dashboard/lotes").header("Authorization",token)).andExpect(status().isOk()).andExpect(jsonPath("length()").value(1));
        String outro = novoEmail(); registrar(outro); String outroToken = login(outro);
        mvc.perform(get("/api/dashboard").param("loteId",String.valueOf(id)).header("Authorization",outroToken)).andExpect(status().isNotFound());
        mvc.perform(get("/api/dashboard/lotes").header("Authorization",outroToken)).andExpect(jsonPath("length()").value(0));
        mvc.perform(get("/api/carteiras").header("Authorization",token)).andExpect(status().isOk()).andExpect(jsonPath("length()").value(1));
        mvc.perform(get("/api/carteiras/"+id+"/clientes").header("Authorization",token))
            .andExpect(status().isOk()).andExpect(jsonPath("total").value(1)).andExpect(jsonPath("itens[0].nome").value("Cliente Exemplo"));
        mvc.perform(get("/api/carteiras/"+id+"/clientes").header("Authorization",outroToken)).andExpect(status().isNotFound());
        mvc.perform(get("/api/carteiras/"+id+"/relatorio").header("Authorization",outroToken)).andExpect(status().isNotFound());
        mvc.perform(get("/api/carteiras").header("Authorization",outroToken)).andExpect(jsonPath("length()").value(0));
        banco.update("update usuarios set perfil='ADMIN' where email=?",outro);
        mvc.perform(get("/api/carteiras/"+id+"/clientes").header("Authorization",login(outro)))
            .andExpect(status().isOk()).andExpect(jsonPath("total").value(1));
        mvc.perform(get("/api/carteiras/"+id+"/relatorio").header("Authorization",login(outro)))
            .andExpect(status().isOk()).andExpect(jsonPath("id").value(id));
    }

    @Test void rejeitarDadosInvalidosEDuplicados() throws Exception {
        String email = novoEmail(); registrar(email); String token = login(email);
        var linha = cliente(); linha.put("nivelCliente","Z"); linha.put("faturamentoAnual",-1);
        mvc.perform(post("/api/clientes/validar").header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(List.of(linha)))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/clientes/analisar").header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(pedido(List.of(linha))))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/clientes/analisar").header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(pedido(List.of(cliente(),cliente()))))).andExpect(status().isBadRequest());
        var incoerente = new HashMap<>(pedido(List.of(cliente()))); incoerente.put("recebidas",1);
        mvc.perform(post("/api/clientes/analisar").header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(incoerente))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/dashboard/lotes").header("Authorization",token)).andExpect(jsonPath("length()").value(0));
    }

    @Test void administrarAcessosComPermissao() throws Exception {
        String adminEmail = novoEmail(); registrar(adminEmail); String token = login(adminEmail);
        mvc.perform(get("/consultores").header("Authorization",token)).andExpect(status().isForbidden());
        banco.update("update usuarios set perfil='ADMIN' where email=?",adminEmail);
        token = login(adminEmail);
        String email = novoEmail();
        var response = mvc.perform(post("/consultores").header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(cadastro(email)))).andExpect(status().isCreated())
            .andExpect(jsonPath("senha").doesNotExist()).andReturn();
        long id = json.readTree(response.getResponse().getContentAsString()).get("id").asLong();
        var alterado = new HashMap<>(cadastro(email)); alterado.put("nome","Consultor atualizado");
        mvc.perform(put("/consultores/"+id).header("Authorization",token).contentType("application/json")
            .content(json.writeValueAsBytes(alterado))).andExpect(status().isOk()).andExpect(jsonPath("nome").value("Consultor atualizado"));
        banco.update("insert into cyra_lotes (usuario_id, arquivo_nome, criado_em, recebidas, validas, resultado) values (?, ?, current_timestamp, 1, 1, '{}')", id, "clientes.csv");
        long loteId = banco.queryForObject("select id from cyra_lotes where usuario_id=?", Long.class, id);
        banco.update("insert into cyra_clientes_processados (lote_id, codigo, nome, consultor, segmento, nivel, faturamento_anual, servicos, data_contratacao) values (?, 'C1', 'Cliente', 'Consultor', 'Serviços', 'A', 1000, 'Cloud', current_date)", loteId);
        mvc.perform(delete("/consultores/"+id).header("Authorization",token)).andExpect(status().isNoContent());
        mvc.perform(get("/consultores/"+id).header("Authorization",token)).andExpect(status().isNotFound());
        assertThat(banco.queryForObject("select count(*) from cyra_lotes where usuario_id=?", Integer.class, id)).isZero();
        assertThat(banco.queryForObject("select count(*) from cyra_clientes_processados where lote_id=?", Integer.class, loteId)).isZero();
    }

    @Test void aprovarRecusarERevogarAcesso() throws Exception {
        String adminEmail=novoEmail(); registrar(adminEmail);
        banco.update("update usuarios set perfil='ADMIN' where email=?",adminEmail);
        String adminToken=login(adminEmail), email=novoEmail();
        var cadastro=mvc.perform(post("/auth/register").contentType("application/json").content(json.writeValueAsBytes(cadastro(email))))
            .andExpect(status().isCreated()).andExpect(jsonPath("status").value("PENDENTE")).andReturn();
        long id=json.readTree(cadastro.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/auth/login").contentType("application/json").content(json.writeValueAsBytes(Map.of("email",email,"senha","Senha1234"))))
            .andExpect(status().isForbidden());
        String comum=novoEmail(); registrar(comum);
        mvc.perform(patch("/consultores/"+id+"/aprovacao").header("Authorization",login(comum)).contentType("application/json")
            .content("{\"decisao\":\"APROVADO\"}")).andExpect(status().isForbidden());
        mvc.perform(patch("/consultores/"+id+"/aprovacao").header("Authorization",adminToken).contentType("application/json")
            .content("{\"decisao\":\"APROVADO\"}")).andExpect(status().isOk()).andExpect(jsonPath("status").value("APROVADO"));
        String token=login(email);
        mvc.perform(patch("/consultores/"+id+"/aprovacao").header("Authorization",adminToken).contentType("application/json")
            .content("{\"decisao\":\"RECUSADO\"}")).andExpect(status().isConflict());
        banco.update("update usuarios set status='RECUSADO' where id=?",id);
        mvc.perform(get("/auth/me").header("Authorization",token)).andExpect(status().isUnauthorized());
        String recusado=novoEmail();
        var result=mvc.perform(post("/auth/register").contentType("application/json").content(json.writeValueAsBytes(cadastro(recusado))))
            .andExpect(status().isCreated()).andReturn();
        long recusadoId=json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(patch("/consultores/"+recusadoId+"/aprovacao").header("Authorization",adminToken).contentType("application/json")
            .content("{\"decisao\":\"RECUSADO\"}")).andExpect(status().isOk());
        mvc.perform(post("/auth/login").contentType("application/json").content(json.writeValueAsBytes(Map.of("email",recusado,"senha","Senha1234"))))
            .andExpect(status().isForbidden());
    }

    @Test void atualizarPerfilComConfirmacaoDeSenha() throws Exception {
        String email=novoEmail(); registrar(email); String token=login(email);
        var perfil=new LinkedHashMap<String,Object>(Map.of("nome","Nome atualizado","email",email,"cargo","Consultor","telefone","11999999999","bio","Equipe comercial"));
        mvc.perform(put("/auth/me").header("Authorization",token).contentType("application/json").content(json.writeValueAsBytes(perfil)))
            .andExpect(status().isOk()).andExpect(jsonPath("usuario.nome").value("Nome atualizado"))
            .andExpect(jsonPath("usuario.cargo").isEmpty()).andExpect(jsonPath("usuario.senha").doesNotExist());
        String novoEmail=novoEmail(); perfil.put("email",novoEmail);
        mvc.perform(put("/auth/me").header("Authorization",token).contentType("application/json").content(json.writeValueAsBytes(perfil)))
            .andExpect(status().isBadRequest());
        perfil.put("senhaAtual","Senha1234");
        var result=mvc.perform(put("/auth/me").header("Authorization",token).contentType("application/json").content(json.writeValueAsBytes(perfil)))
            .andExpect(status().isOk()).andExpect(jsonPath("usuario.email").value(novoEmail)).andReturn();
        String novoToken="Bearer "+json.readTree(result.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(get("/auth/me").header("Authorization",novoToken)).andExpect(status().isOk());
        mvc.perform(get("/auth/me").header("Authorization",token)).andExpect(status().isUnauthorized());
    }
}
