"""Validação no navegador contra serviços locais de teste (portas 15173/18080)."""
from pathlib import Path
import uuid
from playwright.sync_api import sync_playwright, expect

ROOT = Path(__file__).resolve().parent.parent
OUTPUT = ROOT / '.qa'
OUTPUT.mkdir(exist_ok=True)

with sync_playwright() as playwright:
    browser = playwright.chromium.launch(headless=True)
    context = browser.new_context(accept_downloads=True, viewport={'width':1440,'height':1000})
    page = context.new_page()
    errors = []
    page.on('pageerror', lambda error: errors.append(str(error)))
    email = f'interface-{uuid.uuid4().hex}@cyra.test'
    page.goto('http://localhost:15173/dashboard')
    expect(page).to_have_url(__import__('re').compile('/login'))
    page.goto('http://localhost:15173/cadastro')
    page.get_by_label('NOME', exact=True).fill('Teste de Interface')
    page.get_by_label('E-MAIL CORPORATIVO').fill(email)
    page.get_by_label('SENHA', exact=True).fill('Teste1234')
    page.get_by_label('CONFIRMAR SENHA').fill('Teste1234')
    page.get_by_role('button', name='Cadastrar', exact=True).click()
    expect(page).to_have_url('http://localhost:15173/login', timeout=15000)
    page.get_by_label('E-MAIL CORPORATIVO').fill(email)
    page.locator('input[autocomplete=current-password]').fill('Teste1234')
    page.get_by_role('button', name='Entrar', exact=True).click()
    expect(page).to_have_url('http://localhost:15173/dashboard', timeout=15000)
    page.get_by_role('navigation').get_by_role('link', name='Importar base', exact=True).click()
    page.locator('input[type=file]').set_input_files(ROOT/'database/clientes_exemplo.csv')
    with page.expect_download(timeout=150000) as download:
        page.get_by_role('button', name='Processar e gerar PDF', exact=True).click()
    download.value.save_as(OUTPUT/'importacao.pdf')
    expect(page).to_have_url('http://localhost:15173/relatorios', timeout=15000)
    expect(page.get_by_text('Importação e análise salvas com sucesso.', exact=False)).to_be_visible()
    expect(page.locator('.metrics article').nth(0).locator('b')).to_have_text('3')
    expect(page.locator('.metrics article').nth(1).locator('b')).to_have_text('3')
    expect(page.get_by_role('heading', name='Análise da carteira')).to_be_visible()
    page.reload()
    expect(page.locator('.metrics article').nth(0).locator('b')).to_have_text('3', timeout=15000)
    with page.expect_download() as historical_download:
        page.get_by_role('button', name=__import__('re').compile('Baixar PDF')).click()
    historical_download.value.save_as(OUTPUT/'historico.pdf')
    page.get_by_role('link', name='Visão geral', exact=True).click()
    expect(page.locator('.metrics article').first.locator('strong')).to_have_text('3')
    expect(page.locator('.legend')).to_contain_text('Comércio')
    expect(page.locator('.legend')).to_contain_text('Saúde')
    page.locator('.filters select').nth(2).select_option('A')
    expect(page.locator('.metrics article').first.locator('strong')).to_have_text('1')
    page.get_by_role('button', name='Limpar filtros').click()
    expect(page.locator('.metrics article').first.locator('strong')).to_have_text('3')
    assert page.locator('aside').evaluate('el => el.getBoundingClientRect().width') == 256
    page.screenshot(path=str(OUTPUT/'dashboard.png'), full_page=True, animations='disabled')
    page.get_by_role('link', name='Indicadores', exact=True).click()
    expect(page.get_by_role('heading', name='Contratações por mês')).to_be_visible()
    page.set_viewport_size({'width':390,'height':844})
    page.get_by_role('button', name='Abrir navegação').click()
    expect(page.get_by_role('link', name='Relatórios', exact=True)).to_be_visible()
    page.get_by_role('link', name='Relatórios', exact=True).click()
    page.locator('aside').evaluate('el => Promise.all(el.getAnimations().map(a => a.finished.catch(() => {})))')
    assert page.locator('aside').evaluate('el => el.getBoundingClientRect().right') <= 0
    page.screenshot(path=str(OUTPUT/'relatorio-mobile.png'), full_page=True, animations='disabled')
    validacao = page.evaluate('''async () => {
      const { useUploadStore } = await import('/src/stores/uploadStore.js')
      const store = useUploadStore()
      const csv = 'codigo_cliente;nome_cliente;consultor;segmento;nivel_cliente;faturamento_anual;servicos_contratados;data_contratacao\\n' +
        'C1;Cliente Um;Maria;TI;A;1000;Cloud;2026-01-15\\n' +
        'C1;Cliente Dois;Maria;TI;B;2000;Cloud;2026-01-15\\n' +
        'C3;Cliente Tres;Maria;TI;Z;-1;Cloud;2026-02-30'
      store.selecionarArquivo(new File([csv],'invalido.csv',{type:'text/csv'}))
      await store.processarPlanilha()
      const antes = { validos: store.registrosValidos, invalidos: store.registrosComErro,
        tipos: store.errosPorTipo.map(e => e.tipo) }
      const salvo = await store.enviarDadosValidos()
      const analiseVazia = store.estatisticas?.resumo?.clientes
      store.selecionarArquivo(new File(['nome_cliente\\nCliente'],'cabecalho.csv',{type:'text/csv'}))
      await store.processarPlanilha()
      return { ...antes, salvo, analiseVazia, cabecalho:store.erros.some(e => e.linha === 'Cabeçalho'),
        validosCabecalho:store.registrosValidos, envioCabecalho:await store.enviarDadosValidos() }
    }''')
    assert validacao['validos'] == 0 and validacao['invalidos'] == 3, validacao
    assert 'Registro duplicado' in validacao['tipos'], validacao
    assert 'Data inválida' in validacao['tipos'], validacao
    assert validacao['salvo'] and validacao['analiseVazia'] == 0, validacao
    assert validacao['cabecalho'] and validacao['validosCabecalho'] == 0 and not validacao['envioCabecalho'], validacao
    page.get_by_role('button', name='Abrir navegação').click()
    page.get_by_role('button', name='Sair', exact=True).click()
    page.goto('http://localhost:15173/dashboard')
    expect(page).to_have_url(__import__('re').compile('/login'))
    assert not errors, errors
    for pdf in [OUTPUT/'importacao.pdf', OUTPUT/'historico.pdf']:
        assert pdf.read_bytes().startswith(b'%PDF-')
        assert pdf.stat().st_size > 5000
    print('OK: cadastro, login, importação Java/Python, histórico, filtros, indicadores, PDF e navegação mobile.')
    context.close()
    browser.close()
