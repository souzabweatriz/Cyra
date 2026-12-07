package br.com.cyra.backend.controller;

import br.com.cyra.backend.dto.*;
import br.com.cyra.backend.model.Usuario;
import br.com.cyra.backend.service.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class AnaliseController {
    private final LoteService lotes;
    private final ClienteValidacaoService validacao;
    public AnaliseController(LoteService lotes, ClienteValidacaoService validacao) {
        this.lotes = lotes; this.validacao = validacao;
    }
    @PostMapping("/api/clientes/validar")
    public List<ClienteDTO> validar(@jakarta.validation.constraints.NotEmpty
        @jakarta.validation.constraints.Size(max = 10000)
        @RequestBody List<@jakarta.validation.constraints.NotNull @Valid ClienteDTO> clientes) {
        return validacao.validarEPreparar(clientes);
    }
    @PostMapping("/api/clientes/analisar")
    public Map<String, Object> analisar(@AuthenticationPrincipal Usuario usuario,
                                        @Valid @RequestBody ProcessamentoClientesDTO dados) {
        return lotes.processar(usuario, dados);
    }
    @GetMapping("/api/dashboard")
    public Map<String, Object> dashboard(@AuthenticationPrincipal Usuario usuario,
                                         @RequestParam(required = false) Long loteId) {
        return lotes.obter(usuario.getId(), loteId);
    }
    @GetMapping("/api/dashboard/lotes")
    public List<Map<String, Object>> historico(@AuthenticationPrincipal Usuario usuario) {
        return lotes.listar(usuario.getId());
    }
    @GetMapping("/api/health")
    public Map<String, String> saude() { return Map.of("status", "ok"); }
}
