"""Corrige segmentos danificados nos três lotes importados, preservando originais."""
import argparse
from datetime import date
import json
from pathlib import Path
import sys
from urllib.parse import urlsplit

from dotenv import dotenv_values
import psycopg

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "analytics-python"))
from analise import calcular  # noqa: E402
from limpeza import normalizar_segmento  # noqa: E402

parser = argparse.ArgumentParser()
parser.add_argument("--apply", action="store_true", help="Grava as correções no Azure")
args = parser.parse_args()
config = dotenv_values(ROOT / ".env")
url = urlsplit(config["DB_URL"].removeprefix("jdbc:"))
manifesto = json.loads((ROOT / ".qa/importacoes-anexos.json").read_text(encoding="utf-8"))
esperados = {item["id"]: item["arquivoNome"] for item in manifesto if item["salvo"]}

with psycopg.connect(
    host=url.hostname,
    port=url.port or 5432,
    dbname=url.path.lstrip("/"),
    user=config["DB_USER"],
    password=config["DB_PASSWORD"],
    sslmode="require",
    connect_timeout=15,
) as connection:
    with connection.cursor() as cursor:
        for lote_id, arquivo in esperados.items():
            cursor.execute("""
                SELECT l.arquivo_nome, l.recebidas, l.validas, l.resultado
                FROM cyra_lotes l JOIN usuarios u ON u.id = l.usuario_id
                WHERE l.id = %s AND u.email = 'admin@cyra.com.br'
            """, (lote_id,))
            registro = cursor.fetchone()
            if not registro or registro[0] != arquivo:
                raise RuntimeError(f"Lote {lote_id} não corresponde ao manifesto.")
            _, recebidas, validas, texto = registro
            resultado = json.loads(texto)
            linhas = resultado["linhas"]
            if len(linhas) != validas:
                raise RuntimeError(f"Contagem divergente no lote {lote_id}.")
            mudancas = []
            for linha in linhas:
                original = linha["segmento"]
                corrigido = normalizar_segmento(original)
                if corrigido != original:
                    mudancas.append((linha["codigo_cliente"], corrigido))
                    linha["segmento"] = corrigido
            print(f"{arquivo}: {len(mudancas)} segmento(s) para corrigir.")
            if not args.apply or not mudancas:
                continue

            linhas_analise = [
                {**linha, "data_contratacao": date.fromisoformat(linha["data_contratacao"])}
                for linha in linhas
            ]
            correcoes = dict(resultado["estatisticas"].get("correcoes") or {})
            correcoes["segmento"] = correcoes.get("segmento", 0) + len(mudancas)
            resultado["estatisticas"] = calcular(
                linhas_analise, recebidas, recebidas - validas, correcoes
            )
            for codigo, segmento in mudancas:
                cursor.execute("""
                    UPDATE cyra_clientes_processados SET segmento = %s
                    WHERE lote_id = %s AND codigo = %s
                """, (segmento, lote_id, codigo))
                if cursor.rowcount != 1:
                    raise RuntimeError(f"Cliente {codigo} não encontrado no lote {lote_id}.")
            cursor.execute("UPDATE cyra_lotes SET resultado = %s WHERE id = %s", (
                json.dumps(resultado, ensure_ascii=False, allow_nan=False), lote_id
            ))
        if not args.apply:
            connection.rollback()

print("Correção aplicada." if args.apply else "Prévia concluída; nenhum dado alterado.")
