"""Testes de cálculos e contrato HTTP usando apenas unittest e urllib."""
import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import time
import unittest
from urllib.error import HTTPError
from urllib.request import Request, urlopen

from analise import calcular
from limpeza import normalizar_segmento, tratar


def cliente(codigo='C1', faturamento=1000):
    return dict(codigoCliente=codigo, nomeCliente='Empresa Exemplo', consultor='maria da silva',
                segmento='ti', nivelCliente='a', faturamentoAnual=faturamento,
                servicosContratados='cloud;backup;Cloud', dataContratacao='2026-01-15', cidade='Recife', uf='pe')


class AnaliseTests(unittest.TestCase):
    def test_segmentos_danificados_nos_anexos(self):
        exemplos = {
            'Com?rcio': 'Comércio', 'Educa??o': 'Educação',
            'Ind�stria': 'Indústria', 'Sa?de': 'Saúde',
            'Servi?os': 'Serviços',
        }
        for entrada, esperado in exemplos.items():
            self.assertEqual(normalizar_segmento(entrada), esperado)

    def test_limpeza_e_estatisticas(self):
        linhas, erros, correcoes = tratar([cliente(), cliente('C2', 3000)])
        self.assertEqual(erros, [])
        self.assertEqual(linhas[0]['consultor'], 'Maria da Silva')
        self.assertEqual(linhas[0]['segmento'], 'Tecnologia')
        self.assertEqual(linhas[0]['servicos_contratados'], ['Cloud', 'Backup'])
        resultado = calcular(linhas, 3, 1, correcoes)
        resumo = resultado['resumo']
        self.assertEqual(resumo['media'], 2000)
        self.assertEqual(resumo['mediana'], 2000)
        self.assertEqual(resumo['desvioPadrao'], 1000)
        self.assertEqual(resumo['quartis']['q1'], 1500)
        self.assertEqual(resumo['quartis']['q3'], 2500)
        self.assertEqual(resumo['faturamentoTotal'], 4000)
        self.assertEqual(resumo['invalidas'], 1)
        self.assertEqual(resultado['porMes'], [{'mes': '2026-01', 'clientes': 2}])
        self.assertIsNone(resultado['correlacaoServicosFaturamento']['coeficiente'])
        self.assertTrue(resultado['insights'])

    def test_rejeitar_data_nivel_e_faturamento_invalidos(self):
        linha = cliente(faturamento=-1)
        linha['dataContratacao'] = '2026-02-30'
        linha['nivelCliente'] = 'Z'
        tratados, erros, _ = tratar([linha])
        self.assertFalse(tratados)
        self.assertEqual(set(erros[0]['campos']), {'data_contratacao','nivel_cliente','faturamento_anual'})

    def test_base_vazia(self):
        resumo = calcular([], 2, 2)['resumo']
        self.assertEqual(resumo['clientes'], 0)
        self.assertEqual(resumo['media'], 0)
        self.assertEqual(resumo['invalidas'], 2)


class ApiTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with socket.socket() as sock:
            sock.bind(('127.0.0.1', 0))
            port = sock.getsockname()[1]
        cls.url = f'http://127.0.0.1:{port}'
        cls.key = 'chave-de-teste-etl-com-pelo-menos-32-caracteres'
        env = {**os.environ, 'ETL_API_KEY': cls.key}
        cls.process = subprocess.Popen([sys.executable, '-m', 'uvicorn', 'api:app', '--host','127.0.0.1',
                                        '--port', str(port), '--log-level', 'error'],
                                       cwd=Path(__file__).parent, env=env,
                                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        for _ in range(100):
            try:
                with urlopen(cls.url+'/saude', timeout=1) as response:
                    if response.status == 200:
                        return
            except OSError:
                time.sleep(.1)
        cls.process.terminate()
        raise RuntimeError('O serviço Python não iniciou para os testes.')

    @classmethod
    def tearDownClass(cls):
        cls.process.terminate()
        cls.process.wait(timeout=10)

    def post(self, dados, key=None):
        headers = {'Content-Type':'application/json'}
        if key:
            headers['X-ETL-Key'] = key
        request = Request(self.url+'/etl', data=json.dumps(dados).encode(), headers=headers)
        with urlopen(request, timeout=10) as response:
            return json.load(response)

    def test_autenticacao_obrigatoria(self):
        with self.assertRaises(HTTPError) as error:
            self.post({'recebidas':1, 'invalidas':0, 'linhas':[cliente()]})
        self.assertEqual(error.exception.code, 401)

    def test_contrato_json_e_contagens(self):
        resultado = self.post({'recebidas':2,'invalidas':1,'linhas':[cliente()]}, self.key)
        self.assertEqual(resultado['estatisticas']['resumo']['clientes'], 1)
        self.assertEqual(resultado['estatisticas']['resumo']['invalidas'], 1)
        self.assertEqual(resultado['linhas'][0]['data_contratacao'], '2026-01-15')
        with self.assertRaises(HTTPError) as error:
            self.post({'recebidas':1,'invalidas':1,'linhas':[cliente()]}, self.key)
        self.assertEqual(error.exception.code, 422)


if __name__ == '__main__':
    unittest.main()
