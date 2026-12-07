-- PostgreSQL / Azure Database for PostgreSQL.
-- Execute depois da criação das tabelas existentes do Cyra, incluindo usuarios.
-- Com DB_DDL_AUTO=update, o Hibernate também cria estas tabelas automaticamente.
CREATE TABLE IF NOT EXISTS cyra_lotes (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL REFERENCES usuarios(id),
    arquivo_nome VARCHAR(255) NOT NULL,
    criado_em TIMESTAMP WITH TIME ZONE NOT NULL,
    recebidas INTEGER NOT NULL,
    validas INTEGER NOT NULL,
    resultado TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_cyra_lote_usuario ON cyra_lotes(usuario_id, id);

CREATE TABLE IF NOT EXISTS cyra_clientes_processados (
    id BIGSERIAL PRIMARY KEY,
    lote_id BIGINT NOT NULL REFERENCES cyra_lotes(id),
    codigo VARCHAR(30) NOT NULL,
    nome VARCHAR(150) NOT NULL,
    consultor VARCHAR(120) NOT NULL,
    segmento VARCHAR(100) NOT NULL,
    nivel VARCHAR(1) NOT NULL,
    faturamento_anual NUMERIC(18,2) NOT NULL,
    servicos TEXT NOT NULL,
    data_contratacao DATE NOT NULL,
    cidade VARCHAR(100),
    uf VARCHAR(2),
    UNIQUE(lote_id, codigo)
);
