# Cyra — Inteligência de Dados

Para publicar o front na Vercel, as APIs no Render e o PostgreSQL no Neon, siga [DEPLOY_RENDER_NEON.md](DEPLOY_RENDER_NEON.md). O fluxo anterior com Azure está em [DEPLOY.md](DEPLOY.md).

Plataforma de importação, validação e análise de clientes, com a identidade visual do Cyra e os recursos funcionais do projeto de referência.

## Funcionalidades

- Cadastro, login, sessão JWT, BCrypt e proteção das telas internas.
- Validação de e-mail, senha forte e confirmação de senha.
- Importação XLSX, XLS e CSV (10 MB e até 10.000 registros por lote).
- Validação de cabeçalhos, campos obrigatórios, códigos/e-mails duplicados, datas, nível A/B/C, faturamento positivo, UF, espaços e limites de texto.
- Padronização em Java e Python; apenas clientes válidos entram nos indicadores.
- Média, mediana, desvio padrão populacional, mínimo, máximo, amplitude, quartis, coeficiente de variação, modas e correlação de Pearson com valor p quando estimável.
- Dashboard com filtros por segmento, consultor, nível e início do período de contratação; faturamento real por segmento.
- Indicadores por segmento, nível, consultor, serviço e mês, maiores clientes e insights calculados a partir da base.
- Histórico por usuário salvo no banco, incluindo dados recebidos e ocorrências de validação, disponível após entrar novamente.
- PDF com validação, estatísticas, insights, agrupamentos e dados, inclusive para lotes reabertos pelo histórico.
- Gestão de consultores: listar, criar, editar e excluir acessos, com permissão ADMIN verificada no servidor.
- Aprovação e recusa de novos cadastros pelo administrador. Cadastros pendentes/recusados não recebem acesso.
- Perfil com nome, cargo, telefone, biografia e alteração de e-mail/senha mediante confirmação da senha atual.
- Carteiras e clientes com busca, filtros, paginação e acesso ao relatório da importação. Administradores consultam a equipe; consultores acessam suas próprias carteiras.
- Layouts para celular, tablet e desktop, sidebar glass expansível com preferência salva, gráficos reorganizados e notificações toast.

## Arquitetura

```text
frontend/            Vue 3, Pinia, Vue Router, Axios, SheetJS, jsPDF
backend/             Spring Boot, Java 21, Spring Security, JPA, BCrypt, JWT
analytics-python/    FastAPI, pandas, NumPy e SciPy
database/           SQL das novas tabelas e CSV de exemplo
scripts/             Teste de interface no navegador
```

O navegador acessa o Java. O Java autentica o usuário, valida os clientes e chama o Python por HTTP com X-ETL-Key. O Python retorna dados limpos, estatísticas e insights; o Java salva o lote e os clientes em uma transação PostgreSQL. O Python não precisa das credenciais do banco.

As tabelas existentes são preservadas. Novas importações usam `cyra_lotes` (usuário, arquivo, contagens e resultado completo) e `cyra_clientes_processados` (clientes, faturamento, consultor, serviços, data e localização). O frontend utiliza `/api/clientes/analisar`. O endpoint antigo `/api/clientes/importar` continua disponível; dados importados anteriormente por ele não ganham histórico retroativamente.

## PostgreSQL na Azure e variáveis de ambiente

Na raiz:

```powershell
Copy-Item .env.example .env
```

Preencha o `.env` localmente:

```dotenv
DB_URL=jdbc:postgresql://SEU_SERVIDOR.postgres.database.azure.com:5432/SEU_BANCO?sslmode=require
DB_USER=SEU_USUARIO
DB_PASSWORD=SUA_SENHA
JWT_SECRET=SEU_SEGREDO_JWT
ETL_API_KEY=SUA_CHAVE_INTERNA
PYTHON_API_URL=http://127.0.0.1:8000
CORS_ORIGIN=http://localhost:5173
DB_DDL_AUTO=update
```

Gere dois segredos diferentes de pelo menos 32 caracteres, um para JWT_SECRET e outro para ETL_API_KEY. Execute duas vezes e copie cada resultado para a variável correspondente:

```powershell
python -c "import secrets; print(secrets.token_urlsafe(48))"
```

O Java lê o `.env` da raiz quando iniciado em `backend/`. O Python lê o mesmo arquivo. Variáveis de ambiente do sistema ou hospedagem têm prioridade. O arquivo antigo `backend/src/main/resources/application-local.properties` continua compatível; o `.env` da raiz prevalece sobre ele. Nunca coloque senhas ou segredos em variáveis VITE_*, pois elas são públicas no navegador.

No Azure, confirme o banco, o usuário e a liberação de rede para o computador/servidor que executa o Java. `sslmode=require` habilita TLS. Com `DB_DDL_AUTO=update`, o Hibernate cria as novas tabelas e precisa de permissão no esquema. O SQL equivalente está em [database/001_analytics.sql](database/001_analytics.sql). Para migração controlada, aplique o esquema aprovado e use `DB_DDL_AUTO=validate`.

Os testes Java automatizados utilizam H2 em memória. A integração com o PostgreSQL do grupo também foi verificada com cadastro, login, análise Python, histórico e leitura direta dos registros persistidos. Os dados temporários dessa verificação foram removidos ao terminar.

## Executar

Pré-requisitos: Node.js 22.12+ (ou 20.19+), JDK 21, Python 3.11+ e PostgreSQL configurado.

Instale o frontend:

```powershell
cd frontend
npm ci
Copy-Item .env.example .env
```

O `frontend/.env` contém apenas o endereço público da API:

```dotenv
VITE_API_URL=http://localhost:8080
```

A partir da raiz, instale o serviço de análise:

```powershell
python -m venv analytics-python/.venv
analytics-python/.venv/Scripts/python.exe -m pip install -r analytics-python/requirements.txt
```

Inicie os três serviços em terminais separados, a partir da raiz:

```powershell
# Terminal 1 — Python, porta 8000
cd analytics-python
.venv/Scripts/python.exe -m uvicorn api:app --host 127.0.0.1 --port 8000
```

```powershell
# Terminal 2 — Java, porta 8080
cd backend
./mvnw.cmd spring-boot:run
```

```powershell
# Terminal 3 — Vue, porta 5173
cd frontend
npm run dev -- --port 5173
```

Abra http://localhost:5173, cadastre uma conta e importe [database/clientes_exemplo.csv](database/clientes_exemplo.csv).

Depois de gerar o executável Java com `backend/mvnw.cmd -DskipTests package`, você também pode iniciar os três serviços em segundo plano, a partir da raiz:

```powershell
python scripts/iniciar.py
```

Esse atalho lê o `.env`, inicia os serviços nas portas 8000, 8080 e 5173 e registra os processos e logs em `.qa/`. Encerre a execução anterior com `./scripts/parar.ps1` antes de iniciar novamente. O `.env` atual usa `DB_DDL_AUTO=validate`: o Java valida o esquema existente, e alterações de estrutura devem ser aplicadas pelo SQL de migração. A migração [002_aprovacao_perfil.sql](database/002_aprovacao_perfil.sql) adiciona aprovação e perfil, mantendo as contas existentes aprovadas e configurando `PENDENTE` como padrão para futuros registros. Para aplicá-la com o `.env` local, execute `python scripts/aplicar_migracao_002.py`.

A primeira aba é usada para validação e análise. O PDF da importação atual também inclui outras abas; o PDF do histórico usa os dados da primeira aba guardados no banco. Se o Python estiver indisponível, a validação local e seu PDF continuam disponíveis. O relatório informa que o lote não foi salvo e permite tentar salvar/analisar novamente. Uma base sem clientes válidos pode ser salva com os erros, mas não gera indicadores comerciais.

## Administrador

Cadastros públicos recebem perfil USER e situação PENDENTE. Só um administrador pode aprovar ou recusar em **Consultores**. A decisão é validada no servidor; o filtro JWT também verifica a situação atual do usuário a cada requisição. Para habilitar um administrador em outra instalação, cadastre a conta e peça ao responsável pelo banco que execute com o e-mail correto:

```sql
UPDATE usuarios SET perfil = 'ADMIN', status = 'APROVADO' WHERE email = 'administrador@empresa.com';
```

Entre novamente para acessar Consultores no menu. Não existe senha administrativa padrão. Contas com importações vinculadas não podem ser excluídas; a API retorna conflito. O administrador não pode editar ou excluir seu próprio acesso nessa tela.

Nesta instalação, a conta solicitada é `admin@cyra.com.br`. A senha inicial gerada foi salva somente em `.qa/acesso-admin.json`, ignorado pelo Git. É possível alterá-la em **Meu perfil**.

## API

| Método | Rota | Acesso | Finalidade |
| --- | --- | --- | --- |
| POST | /auth/register | Público | Cadastro |
| POST | /auth/login | Público | Login e JWT |
| GET | /auth/me | JWT | Perfil |
| PUT | /auth/me | JWT | Atualizar perfil e renovar token |
| GET | /api/health | Público | Disponibilidade do Java |
| POST | /api/clientes/validar | JWT | Validar e padronizar |
| POST | /api/clientes/analisar | JWT | Analisar e salvar lote |
| POST | /api/clientes/importar | JWT | Importação simples anterior |
| GET | /api/dashboard | JWT | Último lote do usuário |
| GET | /api/dashboard?loteId=123 | JWT | Lote específico do usuário |
| GET | /api/dashboard/lotes | JWT | Histórico do usuário |
| GET/POST | /consultores | ADMIN | Listar/criar acessos |
| GET/PUT/DELETE | /consultores/{id} | ADMIN | Consultar/editar/excluir |
| PATCH | /consultores/{id}/aprovacao | ADMIN | Aprovar ou recusar cadastro pendente |
| GET | /api/carteiras | JWT | Carteiras próprias ou da equipe para ADMIN |
| GET | /api/carteiras/{id}/clientes | JWT | Clientes paginados com filtros |
| GET | /api/carteiras/{id}/relatorio | JWT | Relatório autorizado da carteira |

O payload de `/api/clientes/analisar` contém arquivoNome, recebidas, linhas (clientes válidos em camelCase), erros e originais. O Java verifica o DTO, códigos duplicados e contagens antes de chamar o Python. Apenas o proprietário acessa os detalhes do lote.

O Python expõe GET /saude e POST /etl. /etl exige a mesma ETL_API_KEY do Java e deve permanecer acessível apenas ao backend.

## Verificação

```powershell
# Java: contexto, autenticação, validação, persistência, isolamento e administração
cd backend
./mvnw.cmd test
```

A partir da raiz:

```powershell
# Python: limpeza, estatísticas, casos inválidos e contrato HTTP autenticado
python -m unittest discover -s analytics-python -p "test_*.py" -v

# Build de produção
npm --prefix frontend run build
```

[scripts/testar_interface_v2.py](scripts/testar_interface_v2.py) verifica cadastro pendente, aprovação/recusa, proteção de rotas, perfil persistente, PDF, carteiras, sidebar e layouts de dez telas nas larguras 320, 375, 768, 1024, 1440 e 1920. Requer Playwright, psycopg, os serviços locais ativos e as credenciais administrativas em `.qa/acesso-admin.json`. Usa contas temporárias próprias, removidas ao terminar. [scripts/verificar_azure.py](scripts/verificar_azure.py) faz a verificação da API e da persistência com o mesmo cuidado. Artefatos ficam em `.qa/`, ignorado pelo Git.

As três planilhas fornecidas foram importadas na conta administrativa: `clientes_teste_pronto.csv` (32/32 válidos), `clientes_teste_com_inconsistencias.xlsx` (30/39 válidos, 9 ocorrências) e `clientes_teste.xlsx` (0/5 válidos, 24 ocorrências por dados/colunas ausentes). A última permanece consultável pelo relatório de validação; seus dados incompletos não entram nos indicadores comerciais. O CSV continha 28 segmentos com caracteres substituídos por `?`; os nomes processados e os indicadores foram corrigidos, mantendo as linhas originais para auditoria. O comando idempotente `python scripts/corrigir_segmentos_importados.py --apply` refaz essa correção nos lotes do manifesto local, se necessário.

Projeto acadêmico desenvolvido pela equipe Cyra.
