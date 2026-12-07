package br.com.cyra.backend.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Entity
@Table(name = "cyra_clientes_processados", uniqueConstraints = @UniqueConstraint(columnNames = {"lote_id", "codigo"}))
public class ClienteProcessado {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false) private LoteProcessamento lote;
    @Column(nullable = false, length = 30) private String codigo;
    @Column(nullable = false, length = 150) private String nome;
    @Column(nullable = false, length = 120) private String consultor;
    @Column(nullable = false, length = 100) private String segmento;
    @Column(nullable = false, length = 1) private String nivel;
    @Column(nullable = false, precision = 18, scale = 2) private BigDecimal faturamentoAnual;
    @Column(nullable = false, columnDefinition = "text") private String servicos;
    @Column(nullable = false) private LocalDate dataContratacao;
    @Column(length = 100) private String cidade;
    @Column(length = 2) private String uf;

    protected ClienteProcessado() { }
    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNome() { return nome; }
    public String getConsultor() { return consultor; }
    public String getSegmento() { return segmento; }
    public String getNivel() { return nivel; }
    public BigDecimal getFaturamentoAnual() { return faturamentoAnual; }
    public String getServicos() { return servicos; }
    public LocalDate getDataContratacao() { return dataContratacao; }
    public String getCidade() { return cidade; }
    public String getUf() { return uf; }
    public ClienteProcessado(LoteProcessamento lote, Map<String, Object> linha) {
        this.lote = lote;
        codigo = (String) linha.get("codigo_cliente"); nome = (String) linha.get("nome_cliente");
        consultor = (String) linha.get("consultor"); segmento = (String) linha.get("segmento");
        nivel = (String) linha.get("nivel_cliente");
        faturamentoAnual = new BigDecimal(linha.get("faturamento_anual").toString());
        servicos = String.join(";", ((java.util.List<?>) linha.get("servicos_contratados")).stream().map(Object::toString).toList());
        dataContratacao = LocalDate.parse((String) linha.get("data_contratacao"));
        cidade = (String) linha.get("cidade"); uf = (String) linha.get("uf");
    }
}
