package br.com.cyra.backend.controller;

import br.com.cyra.backend.dto.*;
import br.com.cyra.backend.model.Usuario;
import br.com.cyra.backend.repository.UsuarioRepository;
import br.com.cyra.backend.service.TokenService;
import br.com.cyra.backend.exception.EmailJaCadastradoException;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
public class PerfilController {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final TokenService tokens;
    public PerfilController(UsuarioRepository usuarios, PasswordEncoder senhas, TokenService tokens) {
        this.usuarios = usuarios; this.senhas = senhas; this.tokens = tokens;
    }
    public record Resultado(UsuarioRespostaDTO usuario, String token) { }
    @PutMapping("/auth/me") @Transactional
    public Resultado atualizar(@AuthenticationPrincipal Usuario principal, @Valid @RequestBody PerfilDTO dados) {
        var usuario = usuarios.findById(principal.getId()).orElseThrow();
        if (dados.fotoPerfil() != null && dados.fotoPerfil().length() > 750_000)
            throw new IllegalArgumentException("A foto deve ter menos de 500 KB.");
        var email = dados.email().trim().toLowerCase(java.util.Locale.ROOT);
        boolean trocarSenha = dados.novaSenha() != null && !dados.novaSenha().isEmpty();
        if ((!email.equals(usuario.getEmail()) || trocarSenha) &&
            (dados.senhaAtual() == null || !senhas.matches(dados.senhaAtual(), usuario.getPassword())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirme sua senha atual para alterar e-mail ou senha.");
        usuarios.findByEmail(email).filter(u -> !u.getId().equals(usuario.getId())).ifPresent(u -> { throw new EmailJaCadastradoException(); });
        if (trocarSenha && dados.novaSenha().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("A senha deve ter no máximo 72 bytes.");
        usuario.atualizar(dados.nome().trim(), email, trocarSenha ? senhas.encode(dados.novaSenha()) : usuario.getPassword());
        usuario.atualizarPerfil(usuario.getPerfil() == br.com.cyra.backend.model.Perfil.ADMIN ? dados.cargo() : usuario.getCargo(), dados.telefone(), dados.bio());
        if (dados.fotoPerfil() != null) usuario.atualizarFoto(dados.fotoPerfil());
        usuarios.saveAndFlush(usuario);
        return new Resultado(UsuarioRespostaDTO.de(usuario), tokens.gerar(usuario));
    }
}
