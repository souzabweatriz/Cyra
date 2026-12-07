package br.com.cyra.backend.dto;
import jakarta.validation.constraints.*;
public record EditarConsultorDTO(@NotBlank @Size(max = 100) String nome,
    @NotBlank @Email @Size(max = 150) String email,
    @Pattern(regexp = "^$|^(?=.*[A-Za-z])(?=.*\\d).{8,72}$", message = "Use de 8 a 72 caracteres, com letra e número.") String senha,
    java.time.LocalDate dataNascimento,
    @Pattern(regexp = "^$|\\d{11}") String cpf,
    @Size(max = 30) String telefone) { }
