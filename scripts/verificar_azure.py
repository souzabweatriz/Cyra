"""Verifica a integração local com Azure e remove somente os dados deste teste."""
import json
from pathlib import Path
import secrets
import uuid
from urllib.parse import urlsplit
from urllib.request import Request, urlopen

from dotenv import dotenv_values
import psycopg

ROOT = Path(__file__).resolve().parent.parent
cfg = dotenv_values(ROOT/'.env')
url = urlsplit(cfg['DB_URL'].removeprefix('jdbc:'))
email = f'verificacao-cyra-{uuid.uuid4().hex}@example.invalid'
senha = secrets.token_urlsafe(24) + 'a1'
usuario_id = None
token = None


def chamar(caminho, dados=None, metodo=None, acesso=None):
    headers = {'Content-Type': 'application/json'}
    if acesso or token:
        headers['Authorization'] = f'Bearer {acesso or token}'
    request = Request('http://localhost:8080'+caminho,
                      data=json.dumps(dados).encode() if dados is not None else None, headers=headers, method=metodo)
    with urlopen(request, timeout=150) as resposta:
        return json.load(resposta)


def conectar():
    return psycopg.connect(host=url.hostname, port=url.port or 5432, dbname=url.path.lstrip('/'),
                           user=cfg['DB_USER'], password=cfg['DB_PASSWORD'], sslmode='require', connect_timeout=15)


try:
    usuario = chamar('/auth/register', {'nome': 'Verificacao tecnica Cyra', 'email': email, 'senha': senha})
    usuario_id = usuario['id']
    admin=json.loads((ROOT/'.qa/acesso-admin.json').read_text(encoding='utf-8'))
    admin_token=chamar('/auth/login', {'email':admin['email'],'senha':admin['senha']})['token']
    chamar(f'/consultores/{usuario_id}/aprovacao', {'decisao':'APROVADO'}, metodo='PATCH', acesso=admin_token)
    token = chamar('/auth/login', {'email': email, 'senha': senha})['token']
    assert chamar('/auth/me')['id'] == usuario_id
    print('OK: cadastro e login na API Java.', flush=True)
    linha = dict(codigoCliente='VERIFICACAO-1', nomeCliente='Cliente de teste temporario', consultor='maria da silva',
                 segmento='ti', nivelCliente='a', faturamentoAnual=1200, servicosContratados='Cloud;Backup',
                 dataContratacao='2026-01-15', cidade='Recife', uf='pe')
    originais = [dict(codigo_cliente='VERIFICACAO-1', nome_cliente=linha['nomeCliente'], consultor=linha['consultor'],
                      segmento=linha['segmento'], nivel_cliente=linha['nivelCliente'], faturamento_anual=1200,
                      servicos_contratados='Cloud;Backup', data_contratacao='2026-01-15', cidade='Recife', uf='pe', numero_linha=2)]
    lote = chamar('/api/clientes/analisar', dict(arquivoNome='verificacao-temporaria.csv', recebidas=1,
                                               linhas=[linha], erros=[], originais=originais))
    assert lote['estatisticas']['resumo']['clientes'] == 1
    assert lote['estatisticas']['resumo']['faturamentoTotal'] == 1200
    assert lote['linhas'][0]['segmento'] == 'Tecnologia'
    assert lote['linhas'][0]['consultor'] == 'Maria da Silva'
    assert chamar('/api/dashboard?loteId='+str(lote['id']))['id'] == lote['id']
    assert chamar('/api/dashboard/lotes')[0]['id'] == lote['id']
    with conectar() as conn:
        with conn.cursor() as cur:
            cur.execute('SELECT email FROM usuarios WHERE id=%s', (usuario_id,))
            assert cur.fetchone()[0] == email
            cur.execute('SELECT count(*) FROM cyra_clientes_processados WHERE lote_id=%s', (lote['id'],))
            assert cur.fetchone()[0] == 1
    print('OK: Python, indicadores, historico e persistencia confirmados diretamente na Azure.', flush=True)
finally:
    with conectar() as conn:
        with conn.cursor() as cur:
            cur.execute('SELECT id FROM usuarios WHERE email=%s', (email,))
            usuario = cur.fetchone()
            if usuario:
                identificador = usuario[0]
                cur.execute('DELETE FROM cyra_clientes_processados WHERE lote_id IN (SELECT id FROM cyra_lotes WHERE usuario_id=%s)', (identificador,))
                cur.execute('DELETE FROM cyra_lotes WHERE usuario_id=%s', (identificador,))
                cur.execute('DELETE FROM usuarios WHERE id=%s AND email=%s', (identificador,email))
    print('Dados temporarios desta verificacao removidos.', flush=True)
