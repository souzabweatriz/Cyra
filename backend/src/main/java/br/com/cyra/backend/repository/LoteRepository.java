package br.com.cyra.backend.repository;

import br.com.cyra.backend.model.LoteProcessamento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoteRepository extends JpaRepository<LoteProcessamento, Long> {
    List<LoteProcessamento> findByUsuarioIdOrderByIdDesc(Long usuarioId);
    Optional<LoteProcessamento> findFirstByUsuarioIdOrderByIdDesc(Long usuarioId);
    Optional<LoteProcessamento> findByIdAndUsuarioId(Long id, Long usuarioId);
}
