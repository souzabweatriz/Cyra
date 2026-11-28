package br.com.cyra.backend.service;

import br.com.cyra.backend.dto.CadastroDTO;
import br.com.cyra.backend.exception.EmailJaCadastradoException;
import br.com.cyra.backend.model.Usuario;
import br.com.cyra.backend.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
    }

    public Usuario cadastrar(CadastroDTO dados) {
        String email = dados.email().trim().toLowerCase();
        if (usuarios.existsByEmail(email)) throw new EmailJaCadastradoException();

        String nomePadrao = gerarNomePadrao(email);
        return usuarios.save(new Usuario(nomePadrao, email, passwordEncoder.encode(dados.senha())));
    }

    private String gerarNomePadrao(String email) {
        int arroba = email.indexOf('@');
        String base = arroba > 0 ? email.substring(0, arroba) : email;
        base = base.trim();
        if (base.isEmpty()) base = "usuario";
        return base.length() > 100 ? base.substring(0, 100) : base;
    }
}