"""Inicia Java, Python e frontend usando o .env da raiz, sem abrir terminais."""
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import sys
import time
from urllib.request import urlopen

from dotenv import dotenv_values

ROOT = Path(__file__).resolve().parent.parent
LOGS = ROOT / '.qa'


def porta_ocupada(porta):
    try:
        with socket.create_connection(('127.0.0.1', porta), timeout=1):
            return True
    except OSError:
        return False


def iniciar():
    ocupadas = [str(porta) for porta in (8000, 8080, 5173) if porta_ocupada(porta)]
    if ocupadas:
        raise RuntimeError('Encerre a execucao anterior antes de iniciar. Portas em uso: ' + ', '.join(ocupadas))
    config = dotenv_values(ROOT / '.env')
    for nome in ('DB_URL', 'DB_USER', 'DB_PASSWORD', 'JWT_SECRET', 'ETL_API_KEY'):
        if not config.get(nome) and not os.environ.get(nome):
            raise RuntimeError(f'Preencha {nome} no .env da raiz antes de iniciar.')
    ambiente = {**os.environ, **{k: v for k, v in config.items() if v is not None}}
    ambiente['VITE_API_URL'] = 'http://localhost:8080'
    ambiente['PYTHONUNBUFFERED'] = '1'
    ambiente['PORT'] = '8080'
    java = shutil.which('java')
    node = shutil.which('node')
    jars = sorted((ROOT/'backend/target').glob('*.jar'))
    if not java or not node or not jars:
        raise RuntimeError('Instale Java/Node e execute backend/mvnw.cmd package antes de iniciar.')
    python_venv = ROOT/'analytics-python/.venv/Scripts/python.exe'
    python = str(python_venv) if python_venv.exists() else sys.executable
    servicos = [
        ('Python', 8000, [python, '-m', 'uvicorn', 'api:app', '--host', '127.0.0.1', '--port', '8000'],
         ROOT/'analytics-python', 'http://127.0.0.1:8000/saude'),
        ('Java', 8080, [java, '-jar', str(jars[0]), '--debug=false', '--logging.level.root=INFO',
                       '--logging.level.org.springframework.web=INFO', '--logging.level.org.hibernate.SQL=WARN'],
         ROOT/'backend', 'http://localhost:8080/api/health'),
        ('Frontend', 5173, [node, str(ROOT/'frontend/node_modules/vite/bin/vite.js'), '--configLoader', 'native',
                            '--host', '127.0.0.1', '--port', '5173', '--strictPort'],
         ROOT/'frontend', 'http://localhost:5173'),
    ]
    LOGS.mkdir(exist_ok=True)
    iniciados = []
    estado = {}
    flags = subprocess.CREATE_NO_WINDOW | subprocess.DETACHED_PROCESS if os.name == 'nt' else 0
    try:
        for nome, porta, comando, pasta, url in servicos:
            log = LOGS / f'{nome.lower()}-azure.log'
            with log.open('w', encoding='utf-8') as saida:
                processo = subprocess.Popen(comando, cwd=pasta, env=ambiente, stdin=subprocess.DEVNULL,
                                           stdout=saida, stderr=subprocess.STDOUT, creationflags=flags)
            iniciados.append((nome, processo))
            estado[nome] = {'pid': processo.pid, 'url': url, 'log': str(log)}
        (LOGS/'servicos.json').write_text(json.dumps(estado, indent=2), encoding='utf-8')
        for nome, porta, _, _, url in servicos:
            for tentativa in range(90):
                processo = next((p for n, p in iniciados if n == nome), None)
                if processo is not None and processo.poll() is not None:
                    raise RuntimeError(f'{nome} encerrou ao iniciar. Consulte .qa/{nome.lower()}-azure.log.')
                try:
                    with urlopen(url, timeout=2) as resposta:
                        if resposta.status == 200:
                            print(f'{nome}: OK ({url})', flush=True)
                            break
                except OSError:
                    pass
                time.sleep(1)
            else:
                raise RuntimeError(f'{nome} nao respondeu. Consulte os logs em .qa/.')
        print('Cyra disponivel em http://localhost:5173/login', flush=True)
    except Exception:
        for _, processo in iniciados:
            if processo.poll() is None:
                processo.terminate()
        raise


if __name__ == '__main__':
    try:
        iniciar()
    except Exception as erro:
        print(str(erro), file=sys.stderr)
        sys.exit(1)
