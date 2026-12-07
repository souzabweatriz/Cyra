package br.com.cyra.backend.service;

import br.com.cyra.backend.dto.ProcessamentoClientesDTO;
import br.com.cyra.backend.model.*;
import br.com.cyra.backend.repository.LoteRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoteService {
    private final LoteRepository lotes;
    private final ClienteValidacaoService validacao;
    private final PythonEtlService python;
    private final ObjectMapper json;
    private final EntityManager em;
    public LoteService(LoteRepository lotes, ClienteValidacaoService validacao, PythonEtlService python,
                       ObjectMapper json, EntityManager em) {
        this.lotes = lotes; this.validacao = validacao; this.python = python; this.json = json; this.em = em;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> processar(Usuario usuario, ProcessamentoClientesDTO pedido) {
        if (pedido.recebidas() < pedido.linhas().size() || pedido.originais().size() != pedido.recebidas())
            throw new IllegalArgumentException("As contagens de registros não conferem.");
        var clientes = validacao.validarEPreparar(pedido.linhas());
        var resultado = new LinkedHashMap<>(python.analisar(Map.of("linhas", clientes,
            "recebidas", pedido.recebidas(), "invalidas", pedido.recebidas() - clientes.size())));
        var tratados = (List<Map<String, Object>>) resultado.get("linhas");
        if (tratados == null || !(resultado.get("estatisticas") instanceof Map))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Resposta incompleta do serviço Python.");
        resultado.put("erros", pedido.erros());
        resultado.put("originais", pedido.originais());
        var lote = lotes.save(new LoteProcessamento(usuario, pedido.arquivoNome(), pedido.recebidas(),
            tratados.size(), serializar(resultado)));
        tratados.forEach(linha -> em.persist(new ClienteProcessado(lote, linha)));
        return detalhe(lote);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> obter(Long usuarioId, Long loteId) {
        var lote = loteId == null ? lotes.findFirstByUsuarioIdOrderByIdDesc(usuarioId)
                                  : lotes.findByIdAndUsuarioId(loteId, usuarioId);
        if (lote.isEmpty() && loteId == null) return Map.of();
        return detalhe(lote.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lote não encontrado.")));
    }
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listar(Long usuarioId) {
        return lotes.findByUsuarioIdOrderByIdDesc(usuarioId).stream().map(this::resumo).toList();
    }
    private Map<String, Object> resumo(LoteProcessamento lote) {
        return Map.of("id", lote.getId(), "arquivoNome", lote.getArquivoNome(), "criadoEm", lote.getCriadoEm(),
            "recebidas", lote.getRecebidas(), "validas", lote.getValidas(), "status", "PROCESSADO");
    }
    private Map<String, Object> detalhe(LoteProcessamento lote) {
        try {
            Map<String, Object> resultado = json.readValue(lote.getResultado(), new TypeReference<>() { });
            resultado.putAll(resumo(lote));
            return resultado;
        } catch (JsonProcessingException erro) { throw new IllegalStateException("Lote salvo inválido", erro); }
    }
    private String serializar(Object valor) {
        try { return json.writeValueAsString(valor); }
        catch (JsonProcessingException erro) { throw new IllegalStateException("Não foi possível salvar o resultado", erro); }
    }
}
