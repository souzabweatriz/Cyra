# Publicar o Cyra com Vercel, Render e Neon

O navegador chama somente a API Java. A API Java acessa o PostgreSQL no Neon e chama a API Python com a chave `ETL_API_KEY`. Nunca coloque senhas ou chaves em variáveis `VITE_*` nem no Git.

## 1. Criar o banco no Neon

Crie um projeto PostgreSQL no [Neon](https://console.neon.tech/). Guarde a conexão **direct/unpooled**, o host, o nome do banco, o usuário e a senha em um gerenciador de senhas. Para o Spring Boot, converta a conexão para JDBC:

```text
DB_URL=jdbc:postgresql://HOST_DO_NEON/NOME_DO_BANCO?sslmode=require
DB_USER=USUARIO_DO_NEON
DB_PASSWORD=SENHA_DO_NEON
```

Migre as tabelas e os dados do PostgreSQL `cyra0` antes de apontar a API Java para o Neon. Confirme as contagens de usuários, carteiras, clientes e importações. Mantenha o banco antigo até concluir os testes de login, consulta e importação. O [assistente de migração do Neon](https://neon.com/migration) aceita PostgreSQL da Azure.

## 2. Publicar a API Python no Render

Crie **New > Web Service** a partir de `souzabweatriz/Cyra`, branch `main`:

| Campo | Valor |
| --- | --- |
| Nome | `cyra-api-python` (ou outro disponível) |
| Root Directory | `analytics-python` |
| Language | `Python 3` |
| Build Command | `pip install -r requirements.txt` |
| Start Command | `uvicorn api:app --host 0.0.0.0 --port $PORT` |
| Health Check Path | `/saude` |
| Instance Type | `Free`, se disponível |

Em **Environment**, crie `ETL_API_KEY` com um valor aleatório de pelo menos 32 caracteres. A mesma chave será configurada na API Java. O arquivo `.python-version` fixa Python 3.12 para evitar incompatibilidades de dependências. Após o deploy, teste `https://NOME.onrender.com/saude` e guarde a URL completa, sem barra final.

## 3. Publicar a API Java no Render

Crie outro **New > Web Service** do mesmo repositório e branch:

| Campo | Valor |
| --- | --- |
| Nome | `cyra-api-java` (ou outro disponível) |
| Root Directory | `backend` |
| Language | `Docker` |
| Dockerfile Path | `./Dockerfile` |
| Health Check Path | `/api/health` |
| Instance Type | `Free`, se disponível |

Em **Environment**, configure:

| Variável | Valor |
| --- | --- |
| `DB_URL` | URL JDBC do Neon com `sslmode=require` |
| `DB_USER` | usuário do Neon |
| `DB_PASSWORD` | senha do Neon |
| `JWT_SECRET` | segredo aleatório, diferente da chave Python |
| `ETL_API_KEY` | exatamente a mesma chave da API Python |
| `PYTHON_API_URL` | URL pública da API Python, começando com `https://` |
| `CORS_ORIGIN` | origem exata do site Vercel, sem barra final |
| `DB_DDL_AUTO` | `update` para o esquema atual; não use para substituir a migração dos dados |

O Render fornece `PORT` automaticamente; o Spring Boot já usa essa variável. Teste `https://NOME.onrender.com/api/health`. O `Dockerfile` usa Java 21, e o `.dockerignore` evita incluir arquivos locais e segredos na imagem.

## 4. Publicar o frontend na Vercel

Importe `souzabweatriz/Cyra`, branch `main`, com **Root Directory `frontend`** e preset **Vite**. Configure a variável de ambiente de produção:

```text
VITE_API_URL=https://NOME_DA_API_JAVA.onrender.com
```

Faça o deploy e copie a URL exata do site para `CORS_ORIGIN` na API Java. Após salvar a variável no Render, reinicie ou faça novo deploy da Java. O `frontend/vercel.json` mantém as rotas Vue ao atualizar a página.

## 5. Verificar

Teste nesta ordem: saúde Python, saúde Java, login, consulta de carteiras, importação de planilha, relatório e recarregamento de `/dashboard`. Em serviços gratuitos do Render, a primeira resposta após inatividade pode demorar enquanto o serviço acorda; Java chamando Python pode sofrer esse atraso também.

O plano Free do Render compartilha 750 horas de instância por workspace por mês e cada serviço pode dormir após 15 minutos sem tráfego. A instância gratuita tem 512 MB de RAM; se a Java falhar por memória, confira os logs antes de escolher um plano pago. Consulte [limites do Render](https://render.com/docs/free), [Java via Docker](https://render.com/docs/docker) e [plano do Neon](https://neon.com/pricing).
