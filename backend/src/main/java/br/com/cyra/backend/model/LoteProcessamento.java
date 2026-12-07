package br.com.cyra.backend.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "cyra_lotes", indexes = @Index(name = "idx_cyra_lote_usuario", columnList = "usuario_id,id"))
public class LoteProcessamento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;
    @Column(nullable = false, length = 255)
    private String arquivoNome;
    @Column(nullable = false)
    private Instant criadoEm = Instant.now();
    @Column(nullable = false)
    private int recebidas;
    @Column(nullable = false)
    private int validas;
    @Column(nullable = false, columnDefinition = "text")
    private String resultado;

    protected LoteProcessamento() { }
    public LoteProcessamento(Usuario usuario, String nome, int recebidas, int validas, String resultado) {
        this.usuario = usuario; this.arquivoNome = nome; this.recebidas = recebidas;
        this.validas = validas; this.resultado = resultado;
    }
    public Long getId() { return id; }
    public String getArquivoNome() { return arquivoNome; }
    public Instant getCriadoEm() { return criadoEm; }
    public int getRecebidas() { return recebidas; }
    public int getValidas() { return validas; }
    public String getResultado() { return resultado; }
    public Usuario getUsuario() { return usuario; }
}
