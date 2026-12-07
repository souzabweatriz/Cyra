"""Importa planilhas pelo mesmo fluxo do navegador, usando a conta admin local."""
import argparse
import json
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

ROOT = Path(__file__).resolve().parent.parent

def importar(caminhos):
    acesso = json.loads((ROOT/'.qa/acesso-admin.json').read_text(encoding='utf-8'))
    with sync_playwright() as p:
        browser = p.chromium.launch(headless=True)
        page = browser.new_page(viewport={'width':1440, 'height':1000})
        page.goto('http://localhost:5173/login')
        page.get_by_label('E-MAIL CORPORATIVO').fill(acesso['email'])
        page.locator('input[autocomplete=current-password]').fill(acesso['senha'])
        page.get_by_role('button', name='Entrar', exact=True).click()
        expect(page).to_have_url('http://localhost:5173/dashboard', timeout=30000)
        page.goto('http://localhost:5173/upload')
        existentes = page.evaluate("async () => { const {default:api}=await import('/src/services/api.js'); return (await api.get('/api/carteiras')).data }")
        resultados = []
        for caminho in caminhos:
            arquivo = Path(caminho)
            if not arquivo.is_file():
                raise FileNotFoundError(arquivo.name)
            anterior = next((c for c in existentes if c['arquivoNome'] == arquivo.name and c['email'] == acesso['email']), None)
            if anterior:
                resultados.append(anterior)
                print(arquivo.name, 'JA_IMPORTADO', anterior['validas'], '/', anterior['recebidas'], flush=True)
                continue
            page.locator('input[type=file]').set_input_files(arquivo)
            resultado = page.evaluate('''async () => {
                const {useUploadStore}=await import('/src/stores/uploadStore.js')
                const store=useUploadStore()
                await store.processarPlanilha()
                const salvo=await store.enviarDadosValidos()
                return { salvo, id:store.lote?.id, arquivoNome:store.lote?.arquivoNome,
                    recebidas:store.totalRegistros, validas:store.registrosValidos,
                    ocorrencias:store.totalErros, erro:store.erroImportacao }
            }''')
            assert resultado['salvo'], resultado
            resultados.append(resultado)
            print(arquivo.name, 'IMPORTADO', resultado['validas'], '/', resultado['recebidas'],
                  'ocorrencias:', resultado['ocorrencias'], flush=True)
        (ROOT/'.qa/importacoes-anexos.json').write_text(json.dumps(resultados,ensure_ascii=False,indent=2),encoding='utf-8')
        browser.close()

if __name__ == '__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('arquivos', nargs='+')
    importar(parser.parse_args().arquivos)
