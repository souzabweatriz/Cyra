package br.com.cyra.backend.dto;

import br.com.cyra.backend.model.Usuario;

public record UsuarioRespostaDTO(Long id, String nome, String email, String perfil, String status,
    java.time.Instant criadoEm, String cargo, String telefone, String bio, java.time.LocalDate dataNascimento, String cpf, String fotoPerfil) {
    public static UsuarioRespostaDTO de(Usuario usuario) {
        return new UsuarioRespostaDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPerfil().name(),
            usuario.getStatus().name(), usuario.getCriadoEm(), usuario.getCargo(), usuario.getTelefone(), usuario.getBio(), usuario.getDataNascimento(), usuario.getCpf(), usuario.getFotoPerfil());
    }
}
