package br.com.cyra.backend.dto;

import jakarta.validation.constraints.*;

public record PerfilDTO(
    @NotBlank @Size(max = 100) String nome,
    @NotBlank @Email @Size(max = 150) String email,
    @Size(max = 100) String cargo,
    @Size(max = 30) String telefone,
    @Size(max = 300) String bio,
    @Size(max = 72) String senhaAtual,
    @Pattern(regexp = "^$|^(?=.*[A-Za-z])(?=.*\\d).{8,72}$", message = "Use de 8 a 72 caracteres, com letra e número.") String novaSenha,
    @Pattern(regexp = "^$|^data:image/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$", message = "Envie uma foto PNG, JPEG ou WebP.") String fotoPerfil
) { }
