package br.com.cyra.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

public record ProcessamentoClientesDTO(
    @NotBlank @Size(max = 255) String arquivoNome,
    @NotNull @Min(1) @Max(10000) Integer recebidas,
    @NotNull @Size(max = 10000) List<@NotNull @Valid ClienteDTO> linhas,
    @NotNull @Size(max = 100000) List<Map<String, Object>> erros,
    @NotNull @Size(max = 10000) List<Map<String, Object>> originais
) { }
