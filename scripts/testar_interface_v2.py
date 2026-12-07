"""Confere aprovação, perfil e layouts reais na versão local conectada à Azure."""
import json
from pathlib import Path
import secrets
import uuid
from urllib.parse import urlsplit

from dotenv import dotenv_values
from playwright.sync_api import sync_playwright, expect
import psycopg

ROOT=Path(__file__).resolve().parent.parent
OUTPUT=ROOT/'.qa'
acesso=json.loads((OUTPUT/'acesso-admin.json').read_text(encoding='utf-8'))
cfg=dotenv_values(ROOT/'.env')
u=urlsplit(cfg['DB_URL'].removeprefix('jdbc:'))
identificador=uuid.uuid4().hex[:10]
nome='Validacao Responsiva '+identificador
email=f'ui-v2-{identificador}@example.invalid'
recusado=f'ui-recusado-{identificador}@example.invalid'
senha=secrets.token_urlsafe(18)+'a9'
erros=[]


def login(page,mail,password):
    page.goto('http://localhost:5173/login')
    page.get_by_label('E-MAIL CORPORATIVO').fill(mail)
    page.locator('input[autocomplete=current-password]').fill(password)
    page.get_by_role('button',name='Entrar',exact=True).click()


try:
    with sync_playwright() as p:
        browser=p.chromium.launch(headless=True)
        context=browser.new_context(viewport={'width':1440,'height':1000})
        page=context.new_page()
        page.on('pageerror',lambda e:erros.append(str(e)))
        page.goto('http://localhost:5173/cadastro')
        page.get_by_label('NOME COMPLETO').fill(nome)
        page.get_by_label('E-MAIL CORPORATIVO').fill(email)
        page.get_by_label('SENHA',exact=True).fill(senha)
        page.get_by_label('CONFIRMAR SENHA').fill(senha)
        page.get_by_role('button',name='Solicitar meu acesso',exact=False).click()
        expect(page.get_by_role('heading',name='Solicitação enviada!')).to_be_visible(timeout=30000)
        login(page,email,senha)
        expect(page.locator('.login-error')).to_contain_text('aguardando aprovação',timeout=20000)
        print('OK: cadastro pendente bloqueado no login.',flush=True)
        admin_context=browser.new_context(viewport={'width':1440,'height':1000})
        admin=admin_context.new_page()
        admin.on('pageerror',lambda e:erros.append(str(e)))
        login(admin,acesso['email'],acesso['senha'])
        expect(admin).to_have_url('http://localhost:5173/dashboard',timeout=30000)
        admin.goto('http://localhost:5173/consultores')
        admin.get_by_label('BUSCAR CONSULTOR').fill(email)
        admin.get_by_role('button',name='Aprovar '+nome,exact=True).click()
        expect(admin.get_by_role('status').filter(has_text='já pode acessar')).to_be_visible(timeout=20000)
        login(page,email,senha)
        expect(page).to_have_url('http://localhost:5173/dashboard',timeout=30000)
        page.goto('http://localhost:5173/consultores')
        expect(page).to_have_url('http://localhost:5173/dashboard',timeout=15000)
        page.goto('http://localhost:5173/perfil')
        page.get_by_label('Cargo',exact=True).fill('Consultor de teste')
        page.get_by_label('Sobre você',exact=False).fill('Verificacao temporaria de perfil.')
        page.get_by_role('button',name='Salvar alterações',exact=False).click()
        expect(page.get_by_role('status').filter(has_text='perfil foi atualizado')).to_be_visible(timeout=20000)
        page.reload()
        expect(page.get_by_label('Cargo',exact=True)).to_have_value('Consultor de teste',timeout=20000)
        token=page.evaluate("localStorage.getItem('token')")
        assert page.request.get('http://localhost:8080/auth/me',headers={'Authorization':'Bearer '+token}).status==200
        pendente=admin.request.post('http://localhost:8080/auth/register',data={'nome':'Recusa '+identificador,'email':recusado,'senha':senha})
        assert pendente.status==201
        target=pendente.json()['id']
        proibido=page.request.patch(f'http://localhost:8080/consultores/{target}/aprovacao',data={'decisao':'APROVADO'},headers={'Authorization':'Bearer '+token})
        assert proibido.status==403,(proibido.status,proibido.text())
        admin.get_by_label('BUSCAR CONSULTOR').fill(recusado)
        admin.get_by_role('button',name='Atualizar',exact=False).click()
        admin.get_by_role('button',name='Recusar Recusa '+identificador,exact=True).click()
        admin.get_by_role('dialog').get_by_role('button',name='Recusar cadastro',exact=True).click()
        expect(admin.get_by_role('status').filter(has_text='Solicitação recusada.')).to_be_visible(timeout=20000)
        tentativa=admin.request.post('http://localhost:8080/auth/login',data={'email':recusado,'senha':senha})
        assert tentativa.status==403
        print('OK: aprovacao/recusa exclusiva do admin, perfil persistente e protecao de rotas.',flush=True)
        admin.goto('http://localhost:5173/consultores')
        admin.get_by_label('BUSCAR CONSULTOR').fill('')
        expect(admin.get_by_text('Carregando sua equipe...')).to_be_hidden(timeout=30000)
        admin.screenshot(path=str(OUTPUT/'v2-consultores.png'),full_page=True,animations='disabled')
        admin.goto('http://localhost:5173/dashboard')
        expect(admin.locator('.history select')).to_be_visible()
        expect(admin.locator('.history select')).not_to_have_value('',timeout=30000)
        expect(admin.locator('.metrics article').first.locator('strong')).not_to_have_text('0',timeout=30000)
        expect(admin.locator('.legend')).to_contain_text('Comércio',timeout=30000)
        admin.get_by_role('button',name='Recolher sidebar',exact=True).click()
        expect(admin.locator('.cyra-sidebar')).to_have_class(__import__('re').compile('collapsed'))
        admin.reload()
        expect(admin.locator('.cyra-sidebar')).to_have_class(__import__('re').compile('collapsed'))
        expect(admin.locator('.history select')).not_to_have_value('',timeout=30000)
        expect(admin.locator('.metrics article').first.locator('strong')).not_to_have_text('0',timeout=30000)
        expect(admin.locator('.legend')).to_contain_text('Comércio',timeout=30000)
        admin.get_by_role('button',name='Expandir sidebar',exact=True).click()
        admin.screenshot(path=str(OUTPUT/'v2-dashboard.png'),full_page=True,animations='disabled')
        admin.goto('http://localhost:5173/carteiras')
        expect(admin.locator('.portfolio-selectors select').last).to_be_enabled(timeout=15000)
        csv=next(c for c in admin.request.get('http://localhost:8080/api/carteiras',headers={'Authorization':'Bearer '+admin.evaluate("localStorage.getItem('token')")}).json() if c['arquivoNome']=='clientes_teste_pronto.csv')
        admin.locator('.portfolio-selectors select').last.select_option(str(csv['id']))
        expect(admin.locator('.clients-table tbody tr').first).to_be_visible(timeout=20000)
        expect(admin.locator('.ui-pagination')).to_contain_text('32 clientes',timeout=20000)
        admin.screenshot(path=str(OUTPUT/'v2-carteiras.png'),full_page=True,animations='disabled')
        admin.get_by_role('button',name='Abrir relatório',exact=False).click()
        expect(admin).to_have_url('http://localhost:5173/relatorios',timeout=20000)
        with admin.expect_download(timeout=30000) as pdf:
            admin.get_by_role('button',name=__import__('re').compile('Baixar PDF')).click()
        pdf.value.save_as(OUTPUT/'v2-relatorio.pdf')
        assert (OUTPUT/'v2-relatorio.pdf').read_bytes().startswith(b'%PDF-')
        rotas=['dashboard','carteiras','consultores','graficos','relatorios','perfil','upload']
        verificados=[]
        for largura in [320,375,768,1024,1440,1920]:
            admin.set_viewport_size({'width':largura,'height':950})
            for rota in rotas:
                admin.goto('http://localhost:5173/'+rota)
                expect(admin.locator('main h1')).to_be_visible(timeout=20000)
                largura_real=admin.evaluate('({conteudo:document.documentElement.scrollWidth,janela:innerWidth})')
                assert largura_real['conteudo']<=largura_real['janela']+1,(largura,rota,largura_real)
                verificados.append((largura,rota))
            if largura==375:
                admin.goto('http://localhost:5173/consultores')
                expect(admin.get_by_text('Carregando sua equipe...')).to_be_hidden(timeout=30000)
                admin.get_by_role('button',name='Abrir navegação',exact=True).click()
                expect(admin.get_by_role('button',name='Fechar menu',exact=True)).to_be_focused()
                admin.keyboard.press('Escape')
                expect(admin.get_by_role('button',name='Abrir navegação',exact=True)).to_be_focused()
                admin.screenshot(path=str(OUTPUT/'v2-mobile.png'),full_page=True,animations='disabled')
            for rota in ['cadastro','login','']:
                public=browser.new_page(viewport={'width':largura,'height':950})
                public.goto('http://localhost:5173/'+rota)
                expect(public.locator('main h1,main h2').first).to_be_visible()
                dimensoes=public.evaluate('({conteudo:document.documentElement.scrollWidth,janela:innerWidth})')
                assert dimensoes['conteudo']<=dimensoes['janela']+1,(largura,rota,dimensoes)
                if largura in (375,1440) and rota=='cadastro':
                    public.screenshot(path=str(OUTPUT/f'v2-cadastro-{largura}.png'),full_page=True,animations='disabled')
                public.close()
            print('OK: layouts',largura,'px.',flush=True)
        assert not erros,erros
        print('OK: responsividade em 6 larguras, 10 telas, sidebar persistente, mobile acessivel e toasts.',flush=True)
        browser.close()
finally:
    with psycopg.connect(host=u.hostname,port=u.port or 5432,dbname=u.path.lstrip('/'),user=cfg['DB_USER'],password=cfg['DB_PASSWORD'],sslmode='require',connect_timeout=15) as con:
        with con.cursor() as cur:
            for mail in (email,recusado):
                cur.execute('select id from usuarios where email=%s',(mail,))
                registro=cur.fetchone()
                if registro:
                    cur.execute('delete from usuarios where id=%s and email=%s',(registro[0],mail))
    print('Contas temporarias desta verificacao removidas.',flush=True)
