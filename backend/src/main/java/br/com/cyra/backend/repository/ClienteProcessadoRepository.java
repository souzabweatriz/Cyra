package br.com.cyra.backend.repository;

import br.com.cyra.backend.model.ClienteProcessado;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface ClienteProcessadoRepository extends JpaRepository<ClienteProcessado, Long> {
    @Query("""
        select c from ClienteProcessado c where c.lote.id = :loteId
        and (:busca = '' or lower(c.nome) like concat('%', :busca, '%')
             or lower(c.codigo) like concat('%', :busca, '%') or lower(c.consultor) like concat('%', :busca, '%'))
        and (:nivel = '' or c.nivel = :nivel)
        and (:segmento = '' or c.segmento = :segmento)
        and (:consultor = '' or c.consultor = :consultor)
        order by c.nome, c.id
        """)
    Page<ClienteProcessado> consultar(Long loteId, String busca, String nivel, String segmento, String consultor, Pageable pagina);
    @Query("select distinct c.segmento from ClienteProcessado c where c.lote.id = :loteId order by c.segmento")
    java.util.List<String> segmentos(Long loteId);
    @Query("select distinct c.consultor from ClienteProcessado c where c.lote.id = :loteId order by c.consultor")
    java.util.List<String> consultores(Long loteId);
}
