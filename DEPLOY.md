# Publicar o Cyra

Este projeto usa Vercel para o Vue, Azure App Service para Java e Python, e o PostgreSQL `cyra0`. O navegador chama somente o Java; o Java chama o Python com `X-ETL-Key`.

## 1. Criar os recursos

Na assinatura Azure com acesso ao PostgreSQL, crie um plano App Service **Linux** e dois aplicativos no mesmo plano e na mesma região do banco:

| Aplicativo | Runtime | Exemplo de nome |
| --- | --- | --- |
| API Java | Java SE 21 | `cyra-java-grupo` |
| API Python | Python 3.12 | `cyra-python-grupo` |

Os nomes precisam estar disponíveis na Azure. Confirme a capacidade e o custo do plano antes de criá-lo. A pessoa que executa o deploy precisa de permissão na assinatura ou no grupo de recursos.

## 2. Criar o front na Vercel

Importe `souzabweatriz/Cyra` na Vercel, usando a branch `main` e **Root Directory `frontend`**. Se a Vercel pedir os campos manualmente, escolha Vite, comando `npm run build` e diretório de saída `dist`.

Na variável de ambiente de produção, configure apenas:

```text
VITE_API_URL=https://NOME_DO_APP_JAVA.azurewebsites.net
```

Faça o primeiro deploy e anote a URL estável da Vercel. O arquivo `frontend/vercel.json` permite atualizar diretamente rotas como `/login` e `/dashboard`.

## 3. Gerar pacotes e configurações locais

Pare o Java local antes de reconstruir o JAR. Na raiz do repositório, em PowerShell:

```powershell
Push-Location backend
.\mvnw.cmd clean package
Pop-Location

python scripts/preparar_azure.py `
  --jar-path backend/target/backend-0.0.1-SNAPSHOT.jar `
  --python-url https://NOME_DO_APP_PYTHON.azurewebsites.net `
  --frontend-origin https://NOME_DO_SITE.vercel.app
```

O script lê o `.env` local e produz `.qa/azure/cyra-java.jar`, `.qa/azure/cyra-python.zip` e dois arquivos `*-settings.json`. Estes JSON contêm segredos: a pasta `.qa` é ignorada pelo Git. O script recusa um JAR que contenha `application-local.properties`.

## 4. Configurar e publicar as APIs

Instale a Azure CLI, se necessário, e entre na assinatura da colega que contém os App Services:

```powershell
winget install --exact --id Microsoft.AzureCLI
az login
az account set --subscription "ID_DA_ASSINATURA"
```

Defina o grupo de recursos e os nomes reais dos dois aplicativos:

```powershell
$grupoCyra = "NOME_DO_GRUPO"
$appPythonCyra = "NOME_DO_APP_PYTHON"
$appJavaCyra = "NOME_DO_APP_JAVA"

az webapp config set -g $grupoCyra -n $appPythonCyra --startup-file "python -m uvicorn api:app --host 0.0.0.0 --port 8000"
az webapp config appsettings set -g $grupoCyra -n $appPythonCyra --settings "@.qa/azure/python-settings.json" --output none
az webapp config appsettings set -g $grupoCyra -n $appJavaCyra --settings "@.qa/azure/java-settings.json" --output none

az webapp deploy -g $grupoCyra -n $appPythonCyra --src-path .qa/azure/cyra-python.zip --type zip
az webapp deploy -g $grupoCyra -n $appJavaCyra --src-path .qa/azure/cyra-java.jar --type jar
```

O ZIP do Python tem `requirements.txt` na raiz e usa `SCM_DO_BUILD_DURING_DEPLOYMENT=true` para instalar as dependências. O Java usa as variáveis `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `ETL_API_KEY`, `PYTHON_API_URL` e `CORS_ORIGIN` geradas pelo script. A chave `ETL_API_KEY` precisa ser a mesma nos dois aplicativos.

Se o PostgreSQL usar acesso público, libere no firewall do banco os **endereços de saída possíveis do App Service Java**. Eles aparecem na página **Properties** do aplicativo na Azure. Se o banco usar acesso privado, configure a integração de rede correspondente. Não é necessário expor a senha do banco à Vercel ou ao Python.

## 5. Conferir

Abra:

```text
https://NOME_DO_APP_PYTHON.azurewebsites.net/saude
https://NOME_DO_APP_JAVA.azurewebsites.net/api/health
```

Ambos devem retornar `{"status":"ok"}`. Depois abra a URL da Vercel, teste login, cadastro, importação de planilha e recarregamento de `/dashboard`. Se a URL da Vercel mudar, atualize `CORS_ORIGIN` no Java e reinicie o aplicativo.

Referências: [App Service Python](https://learn.microsoft.com/azure/app-service/quickstart-python), [deploy de JAR e ZIP](https://learn.microsoft.com/azure/app-service/deploy-zip), [Vite na Vercel](https://vercel.com/docs/frameworks/frontend/vite), [firewall do PostgreSQL](https://learn.microsoft.com/en-us/azure/postgresql/security/security-firewall-rules).
