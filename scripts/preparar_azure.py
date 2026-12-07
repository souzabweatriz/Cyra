"""Prepara pacotes e, opcionalmente, variáveis para os App Services do Cyra."""
import argparse
import json
from pathlib import Path
import shutil
from urllib.parse import urlsplit
from zipfile import ZipFile, ZIP_DEFLATED

from dotenv import dotenv_values

ROOT = Path(__file__).resolve().parent.parent
OUTPUT = ROOT / '.qa/azure'
PYTHON_FILES = ('api.py', 'analise.py', 'limpeza.py', 'insights.py', 'requirements.txt')


def preparar(python_url=None, frontend_origin=None, jar_path=None):
    jar = Path(jar_path).resolve() if jar_path else ROOT / 'backend/target/backend-0.0.1-SNAPSHOT.jar'
    if not jar.is_file():
        raise RuntimeError('Gere o JAR com backend/mvnw.cmd package antes de preparar a publicação.')
    with ZipFile(jar) as package:
        contents = set(package.namelist())
    if 'BOOT-INF/classes/application.properties' not in contents:
        raise RuntimeError('O JAR informado não é um pacote executável do Spring Boot.')
    if 'BOOT-INF/classes/application-local.properties' in contents:
        raise RuntimeError('O JAR contém application-local.properties com configuração privada. Gere um build limpo.')
    if bool(python_url) != bool(frontend_origin):
        raise ValueError('Informe --python-url e --frontend-origin juntos.')
    settings = None
    if python_url:
        parsed = urlsplit(python_url)
        if parsed.scheme != 'https' or not parsed.hostname or parsed.username or parsed.password or parsed.path not in ('', '/') or parsed.query or parsed.fragment:
            raise ValueError('--python-url deve ser a URL HTTPS raiz do App Service Python.')
        origin = urlsplit(frontend_origin)
        if origin.scheme not in ('http', 'https') or not origin.hostname or origin.username or origin.password or origin.path not in ('', '/') or origin.query or origin.fragment:
            raise ValueError('--frontend-origin deve conter a origem do frontend, sem caminho.')
        config = dotenv_values(ROOT / '.env')
        required = ('DB_URL', 'DB_USER', 'DB_PASSWORD', 'JWT_SECRET', 'ETL_API_KEY')
        missing = [key for key in required if not config.get(key)]
        if missing:
            raise ValueError('Preencha o .env local. Variáveis ausentes: ' + ', '.join(missing))
        if len(config['JWT_SECRET']) < 32 or len(config['ETL_API_KEY']) < 32:
            raise ValueError('JWT_SECRET e ETL_API_KEY precisam ter pelo menos 32 caracteres.')
        settings = {
            'java': {**{key: config[key] for key in required},
                     'DB_DDL_AUTO': 'validate', 'PYTHON_API_URL': python_url.rstrip('/'),
                     'CORS_ORIGIN': frontend_origin.rstrip('/'), 'PORT': '8080'},
            'python': {'ETL_API_KEY': config['ETL_API_KEY'],
                       'SCM_DO_BUILD_DURING_DEPLOYMENT': 'true'},
        }

    OUTPUT.mkdir(parents=True, exist_ok=True)
    shutil.copy2(jar, OUTPUT / 'cyra-java.jar')
    with ZipFile(OUTPUT / 'cyra-python.zip', 'w', ZIP_DEFLATED) as package:
        for name in PYTHON_FILES:
            package.write(ROOT / 'analytics-python' / name, arcname=name)
    if settings:
        for service, values in settings.items():
            (OUTPUT / f'{service}-settings.json').write_text(
                json.dumps([{'name': key, 'value': value, 'slotSetting': False}
                            for key, value in values.items()], indent=2, ensure_ascii=False),
                encoding='utf-8'
            )
        print('Variáveis geradas em .qa/azure/*-settings.json. Contêm segredos e estão ignoradas pelo Git.')
    print('Pacotes prontos em .qa/azure/cyra-java.jar e .qa/azure/cyra-python.zip.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--python-url')
    parser.add_argument('--frontend-origin')
    parser.add_argument('--jar-path', help='JAR do Java gerado em uma pasta de build limpa')
    args = parser.parse_args()
    preparar(args.python_url, args.frontend_origin, args.jar_path)
