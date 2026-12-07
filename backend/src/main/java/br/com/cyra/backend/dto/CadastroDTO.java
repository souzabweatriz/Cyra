package br.com.cyra.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CadastroDTO(
    @NotBlank(message = "Informe o nome") @Size(max = 100, message = "Nome com no máximo 100 caracteres") String nome,
    @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Pattern(regexp = "(?i)^[a-z0-9._%+-]+@cyra\\.com\\.br$", message = "Use um e-mail @cyra.com.br") @Size(max = 150) String email,
    @NotBlank(message = "Informe a senha") @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$", message = "A senha deve ter de 8 a 72 caracteres, com letras e números") String senha,
    @jakarta.validation.constraints.NotNull java.time.LocalDate dataNascimento,
    @NotBlank @Pattern(regexp = "\\d{11}", message = "Informe os 11 dígitos do CPF") String cpf,
    @NotBlank @Pattern(regexp = "\\+?[0-9 ()-]{10,20}", message = "Informe um telefone válido") String telefone
) { }
