"""Serviço interno de análise. A API Java controla usuários e persistência."""
import hmac
import os
from pathlib import Path

from dotenv import load_dotenv
from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.encoders import jsonable_encoder
from pydantic import BaseModel, Field

from analise import calcular
from limpeza import tratar

load_dotenv(Path(__file__).with_name('.env'))
load_dotenv(Path(__file__).resolve().parent.parent / '.env')
app = FastAPI(title='Cyra — Análise de dados', docs_url=None, redoc_url=None)


def autenticar(x_etl_key: str | None = Header(default=None)):
    chave = os.getenv('ETL_API_KEY', '')
    if len(chave) < 32:
        raise HTTPException(503, 'Configure ETL_API_KEY com pelo menos 32 caracteres.')
    if not hmac.compare_digest(x_etl_key or '', chave):
        raise HTTPException(401, 'Chave do serviço inválida.')


class PedidoETL(BaseModel):
    recebidas: int = Field(ge=0, le=10000)
    invalidas: int = Field(ge=0)
    linhas: list[dict] = Field(max_length=10000)


@app.get('/saude')
def saude():
    return {'status': 'ok'}


@app.post('/etl', dependencies=[Depends(autenticar)])
def analisar(pedido: PedidoETL):
    if pedido.recebidas != len(pedido.linhas) + pedido.invalidas:
        raise HTTPException(422, 'As contagens de linhas não conferem.')
    tratados, rejeitados, correcoes = tratar(pedido.linhas)
    return jsonable_encoder({
        'linhas': tratados,
        'rejeitadas': rejeitados,
        'estatisticas': calcular(tratados, pedido.recebidas,
                                 pedido.invalidas + len(rejeitados), correcoes),
    })
