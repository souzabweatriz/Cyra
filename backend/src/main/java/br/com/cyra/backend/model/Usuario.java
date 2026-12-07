package br.com.cyra.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Entity
@Table(name = "usuarios")
public class Usuario implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(nullable = false, length = 100)
    private String senha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Perfil perfil = Perfil.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusCadastro status = StatusCadastro.APROVADO;

    @Column(length = 100) private String cargo;
    @Column(length = 30) private String telefone;
    @Column(length = 300) private String bio;
    @Column(name = "data_nascimento") private java.time.LocalDate dataNascimento;
    @Column(length = 11, unique = true) private String cpf;
    @Column(name = "foto_perfil", columnDefinition = "text") private String fotoPerfil;
    @jakarta.persistence.Version
    @Column(nullable = false) private long versao;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm = Instant.now();

    protected Usuario() { }

    public Usuario(String nome, String email, String senha) {
        this.nome = nome;
        this.email = email;
        this.senha = senha;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public Perfil getPerfil() { return perfil; }
    public Instant getCriadoEm() { return criadoEm; }
    public StatusCadastro getStatus() { return status; }
    public void setStatus(StatusCadastro status) { this.status = status; }
    public String getCargo() { return cargo; }
    public String getTelefone() { return telefone; }
    public String getBio() { return bio; }
    public java.time.LocalDate getDataNascimento() { return dataNascimento; }
    public String getCpf() { return cpf; }
    public String getFotoPerfil() { return fotoPerfil; }
    public void atualizarCadastro(java.time.LocalDate dataNascimento, String cpf, String telefone) {
        this.dataNascimento = dataNascimento; this.cpf = cpf; this.telefone = telefone;
    }
    public void atualizarFoto(String fotoPerfil) { this.fotoPerfil = fotoPerfil; }
    public void atualizarPerfil(String cargo, String telefone, String bio) {
        this.cargo = cargo; this.telefone = telefone; this.bio = bio;
    }
    public void atualizar(String nome, String email, String senha) {
        this.nome = nome; this.email = email; this.senha = senha;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + perfil.name()));
    }

    @Override
    public String getPassword() { return senha; }

    @Override
    public String getUsername() { return email; }
}
