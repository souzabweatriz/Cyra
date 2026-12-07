package br.com.cyra.backend.controller;

import br.com.cyra.backend.model.*;
import br.com.cyra.backend.repository.*;
import jakarta.persistence.EntityManager;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/carteiras")
@Transactional(readOnly = true)
public class CarteiraController {
    private final EntityManager em;
    private final LoteRepository lotes;
    private final ClienteProcessadoRepository clientes;
    private final br.com.cyra.backend.service.LoteService analises;
    public CarteiraController(EntityManager em, LoteRepository lotes, ClienteProcessadoRepository clientes,
        br.com.cyra.backend.service.LoteService analises) {
        this.em = em; this.lotes = lotes; this.clientes = clientes; this.analises = analises;
    }
    @GetMapping("/{id}/relatorio")
    public Map<String,Object> relatorio(@PathVariable Long id, @AuthenticationPrincipal Usuario usuario) {
        var lote = (usuario.getPerfil() == Perfil.ADMIN ? lotes.findById(id) : lotes.findByIdAndUsuarioId(id, usuario.getId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Carteira não encontrada."));
        return analises.obter(lote.getUsuario().getId(), id);
    }
    public record Carteira(Long id, String arquivoNome, java.time.Instant criadoEm, Long usuarioId,
                            String consultor, String email, int recebidas, int validas) { }
    public record Cliente(Long id, String codigo, String nome, String consultor, String segmento, String nivel,
        java.math.BigDecimal faturamentoAnual, String servicos, java.time.LocalDate dataContratacao, String cidade, String uf) {
        static Cliente de(ClienteProcessado c) {
            return new Cliente(c.getId(), c.getCodigo(), c.getNome(), c.getConsultor(), c.getSegmento(), c.getNivel(),
                c.getFaturamentoAnual(), c.getServicos(), c.getDataContratacao(), c.getCidade(), c.getUf());
        }
    }
    @GetMapping
    public List<Carteira> listar(@AuthenticationPrincipal Usuario usuario) {
        return em.createQuery("""
            select new br.com.cyra.backend.controller.CarteiraController$Carteira(
              l.id, l.arquivoNome, l.criadoEm, u.id, u.nome, u.email, l.recebidas, l.validas)
            from LoteProcessamento l join l.usuario u where (:admin = true or u.id = :usuarioId) order by l.id desc
            """, Carteira.class).setParameter("admin", usuario.getPerfil() == Perfil.ADMIN)
            .setParameter("usuarioId", usuario.getId()).getResultList();
    }
    @GetMapping("/{id}/clientes")
    public Map<String, Object> consultar(@PathVariable Long id, @AuthenticationPrincipal Usuario usuario,
        @RequestParam(defaultValue = "") String busca, @RequestParam(defaultValue = "") String nivel,
        @RequestParam(defaultValue = "") String segmento, @RequestParam(defaultValue = "0") int pagina,
        @RequestParam(defaultValue = "") String consultor,
        @RequestParam(defaultValue = "20") int tamanho) {
        // Retorna 404 também quando o lote pertence a outro consultor.
        var lote = (usuario.getPerfil() == Perfil.ADMIN ? lotes.findById(id) : lotes.findByIdAndUsuarioId(id, usuario.getId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Carteira não encontrada."));
        var resultado = clientes.consultar(id, busca.trim().toLowerCase(Locale.ROOT), nivel, segmento, consultor,
            PageRequest.of(Math.max(pagina, 0), Math.max(1, Math.min(tamanho, 100))));
        return Map.of("itens", resultado.map(Cliente::de).getContent(), "total", resultado.getTotalElements(),
            "pagina", resultado.getNumber(), "paginas", resultado.getTotalPages(), "segmentos", clientes.segmentos(id), "consultores", clientes.consultores(id),
            "arquivoNome", lote.getArquivoNome());
    }
}
