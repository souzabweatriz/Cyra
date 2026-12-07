"""Inicia somente o backend Java para recuperar o site quando ele parou."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
from urllib.request import urlopen

from dotenv import dotenv_values

ROOT = Path(__file__).resolve().parent.parent
JAR = ROOT / "backend/target/backend-0.0.1-SNAPSHOT.jar"
LOG = ROOT / ".qa/java-azure.log"
HEALTH = "http://127.0.0.1:8080/api/health"


def iniciar():
    try:
        with urlopen(HEALTH, timeout=2) as response:
            if response.status == 200:
                print("Java já está respondendo na porta 8080.")
                return
    except OSError:
        pass

    java = shutil.which("java")
    if not java or not JAR.is_file():
        raise RuntimeError("Java ou o JAR do backend não foi encontrado. Gere-o com backend/mvnw.cmd package.")

    environment = os.environ.copy()
    environment.update({key: value for key, value in dotenv_values(ROOT / ".env").items() if value is not None})
    environment["PORT"] = "8080"
    LOG.parent.mkdir(exist_ok=True)
    with LOG.open("w", encoding="utf-8") as output:
        process = subprocess.Popen(
            [java, "-jar", str(JAR), "--debug=false", "--logging.level.root=INFO"],
            cwd=ROOT / "backend",
            env=environment,
            stdin=subprocess.DEVNULL,
            stdout=output,
            stderr=subprocess.STDOUT,
            creationflags=subprocess.CREATE_NO_WINDOW | subprocess.DETACHED_PROCESS if os.name == "nt" else 0,
        )

    for _ in range(90):
        try:
            with urlopen(HEALTH, timeout=2) as response:
                if response.status == 200:
                    print("Java respondeu na porta 8080. O site já pode chamar a API.")
                    return
        except OSError:
            pass
        if process.poll() is not None:
            raise RuntimeError(f"Java encerrou durante a inicialização. Consulte {LOG}.")
        time.sleep(1)
    raise RuntimeError(f"Java ainda não respondeu. Consulte {LOG}.")


if __name__ == "__main__":
    try:
        iniciar()
    except Exception as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
