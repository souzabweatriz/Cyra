package br.com.cyra.backend.controller;

import br.com.cyra.backend.dto.*;
import br.com.cyra.backend.exception.EmailJaCadastradoException;
import br.com.cyra.backend.model.Usuario;
import br.com.cyra.backend.repository.UsuarioRepository;
import br.com.cyra.backend.service.UsuarioService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/consultores")
public class ConsultorController {
    private final UsuarioRepository usuarios;
    private final UsuarioService cadastro;
    private final PasswordEncoder senhas;
    private final jakarta.persistence.EntityManager em;
    public ConsultorController(UsuarioRepository usuarios, UsuarioService cadastro, PasswordEncoder senhas, jakarta.persistence.EntityManager em) {
        this.usuarios = usuarios; this.cadastro = cadastro; this.senhas = senhas; this.em = em;
    }
    @GetMapping
    public List<UsuarioRespostaDTO> listar() {
        return usuarios.findAll().stream().map(UsuarioRespostaDTO::de).toList();
    }
    @GetMapping("/{id}")
    public UsuarioRespostaDTO buscar(@PathVariable Long id) { return UsuarioRespostaDTO.de(obter(id)); }

    public record AprovacaoDTO(@jakarta.validation.constraints.NotNull br.com.cyra.backend.model.StatusCadastro decisao) { }
    @PatchMapping("/{id}/aprovacao") @Transactional
    public UsuarioRespostaDTO decidir(@PathVariable Long id, @Valid @RequestBody AprovacaoDTO dados,
                                       @AuthenticationPrincipal Usuario atual) {
        var usuario = obter(id);
        if (id.equals(atual.getId()) || usuario.getPerfil() == br.com.cyra.backend.model.Perfil.ADMIN)
            throw new IllegalArgumentException("Não é possível alterar a aprovação de administradores.");
        if (dados.decisao() == br.com.cyra.backend.model.StatusCadastro.PENDENTE)
            throw new IllegalArgumentException("Escolha aprovar ou recusar o cadastro.");
        if (usuario.getStatus() != br.com.cyra.backend.model.StatusCadastro.PENDENTE)
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT, "Este cadastro já foi analisado.");
        usuario.setStatus(dados.decisao());
        if (dados.decisao() == br.com.cyra.backend.model.StatusCadastro.APROVADO)
            usuario.atualizarPerfil("Consultor", usuario.getTelefone(), usuario.getBio());
        return UsuarioRespostaDTO.de(usuarios.saveAndFlush(usuario));
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public UsuarioRespostaDTO criar(@Valid @RequestBody CadastroDTO dados) {
        return UsuarioRespostaDTO.de(cadastro.cadastrar(dados));
    }
    @PutMapping("/{id}") @Transactional
    public UsuarioRespostaDTO atualizar(@PathVariable Long id, @Valid @RequestBody EditarConsultorDTO dados,
                                         @AuthenticationPrincipal Usuario atual) {
        if (id.equals(atual.getId())) throw new IllegalArgumentException("Use outra conta administradora para alterar seu próprio acesso.");
        var usuario = obter(id);
        var email = dados.email().trim().toLowerCase(java.util.Locale.ROOT);
        usuarios.findByEmail(email).filter(u -> !u.getId().equals(id)).ifPresent(u -> { throw new EmailJaCadastradoException(); });
        if (dados.senha() != null && dados.senha().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("A senha deve ter no máximo 72 bytes.");
        usuario.atualizar(dados.nome().trim(), email,
            dados.senha() == null || dados.senha().isBlank() ? usuario.getPassword() : senhas.encode(dados.senha()));
        usuario.atualizarPerfil("Consultor", usuario.getTelefone(), usuario.getBio());
        if (dados.dataNascimento() != null && dados.cpf() != null && dados.telefone() != null)
            usuario.atualizarCadastro(dados.dataNascimento(), dados.cpf(), dados.telefone());
        return UsuarioRespostaDTO.de(usuarios.save(usuario));
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void excluir(@PathVariable Long id, @AuthenticationPrincipal Usuario atual) {
        if (id.equals(atual.getId())) throw new IllegalArgumentException("Você não pode excluir seu próprio acesso.");
        var usuario = obter(id);
        em.createNativeQuery("DELETE FROM cyra_clientes_processados WHERE lote_id IN (SELECT id FROM cyra_lotes WHERE usuario_id = :id)")
            .setParameter("id", id).executeUpdate();
        em.createNativeQuery("DELETE FROM cyra_lotes WHERE usuario_id = :id").setParameter("id", id).executeUpdate();
        usuarios.delete(usuario);
        usuarios.flush();
    }
    private Usuario obter(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Consultor não encontrado."));
    }
}
