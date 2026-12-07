package br.com.cyra.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PythonEtlService {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final String url;
    private final String chave;
    public PythonEtlService(ObjectMapper json, @Value("${cyra.python.url}") String url,
                            @Value("${cyra.python.key}") String chave) {
        this.json = json; this.url = url.replaceAll("/+$", ""); this.chave = chave;
    }
    public Map<String, Object> analisar(Map<String, Object> dados) {
        if (chave.length() < 32) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Configure ETL_API_KEY com pelo menos 32 caracteres nos serviços Java e Python.");
        try {
            var pedido = HttpRequest.newBuilder(URI.create(url + "/etl"))
                .timeout(Duration.ofSeconds(120)).header("Content-Type", "application/json")
                .header("X-ETL-Key", chave)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(dados))).build();
            var resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
            if (resposta.statusCode() != 200) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "O serviço Python não concluiu a análise. Verifique a configuração e os logs do serviço.");
            return json.readValue(resposta.body(), new TypeReference<>() { });
        } catch (ResponseStatusException erro) { throw erro;
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Análise interrompida.", erro);
        } catch (java.io.IOException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Não foi possível acessar o Python. Inicie o serviço de análise e tente novamente.", erro);
        }
    }
}
