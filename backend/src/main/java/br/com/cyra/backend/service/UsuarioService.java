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
        if (!cpfValido(dados.cpf())) throw new IllegalArgumentException("CPF inválido.");
        if (usuarios.existsByEmail(email)) throw new EmailJaCadastradoException();
        if (dados.senha().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("A senha deve ter no máximo 72 bytes. Reduza a quantidade de caracteres.");
        var usuario = new Usuario(dados.nome().trim(), email, passwordEncoder.encode(dados.senha()));
        if (dados.dataNascimento().isAfter(java.time.LocalDate.now()) || dados.dataNascimento().isBefore(java.time.LocalDate.now().minusYears(120)))
            throw new IllegalArgumentException("Confira a data de nascimento.");
        usuario.atualizarCadastro(dados.dataNascimento(), dados.cpf(), dados.telefone().trim());
        usuario.setStatus(br.com.cyra.backend.model.StatusCadastro.PENDENTE);
        return usuarios.save(usuario);
    }
    private static boolean cpfValido(String cpf) {
        if (cpf == null || !cpf.matches("\\d{11}") || cpf.chars().distinct().count() == 1) return false;
        for (int digito = 9; digito <= 10; digito++) {
            int soma = 0;
            for (int i = 0; i < digito; i++) soma += (cpf.charAt(i) - '0') * (digito + 1 - i);
            int resto = 11 - soma % 11;
            if (cpf.charAt(digito) - '0' != (resto >= 10 ? 0 : resto)) return false;
        }
        return true;
    }
}
