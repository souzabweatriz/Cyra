import { defineStore } from 'pinia'

import api from '../services/api'


const CAMPOS_OBRIGATORIOS = [
  'codigo_cliente',
  'nome_cliente',
  'consultor',
  'segmento',
  'nivel_cliente',
  'faturamento_anual',
  'servicos_contratados',
  'data_contratacao'
]

const ALIASES_DE_COLUNA = {
  codigo_cliente: ['codigo_cliente', 'codigo cliente', 'codigo', 'id cliente'],
  nome_cliente: ['nome_cliente', 'nome cliente', 'nome', 'cliente'],
  email: ['email', 'e-mail', 'email cliente'],
  consultor: ['consultor', 'nome consultor'],
  segmento: ['segmento'],
  nivel_cliente: ['nivel_cliente', 'nivel cliente', 'nivel'],
  faturamento_anual: ['faturamento_anual', 'faturamento anual', 'faturamento'],
  servicos_contratados: ['servicos_contratados', 'servicos contratados'],
  data_contratacao: ['data_contratacao', 'data contratacao'],
  cidade: ['cidade'],
  uf: ['uf']
}

const rotulos = {
  codigo_cliente: 'Código do cliente',
  nome_cliente: 'Nome do cliente',
  email: 'E-mail',
  consultor: 'Consultor',
  segmento: 'Segmento',
  nivel_cliente: 'Nível do cliente',
  faturamento_anual: 'Faturamento anual',
  servicos_contratados: 'Serviços contratados',
  data_contratacao: 'Data de contratação',
  cidade: 'Cidade',
  uf: 'UF',
  arquivo: 'Arquivo'
}

function normalizarTexto(valor) {
  return String(valor ?? '').trim()
}

function normalizarChave(valor) {
  return normalizarTexto(valor)
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
}

function paraNumero(valor) {
  if (typeof valor === 'number') return valor

  const texto = normalizarTexto(valor)
    .replace(/R\$/gi, '')
    .replace(/\s/g, '')

  if (!texto) return Number.NaN

  const numeroBrasileiro = texto.includes(',')
    ? texto.replace(/\./g, '').replace(',', '.')
    : texto

  return Number(numeroBrasileiro)
}

function textoPadronizado(valor) {
  return normalizarTexto(valor).replace(/\s+/g, ' ')
}

function dataISO(valor) {
  if (valor instanceof Date && !Number.isNaN(valor.getTime())) {
    return `${valor.getFullYear()}-${String(valor.getMonth() + 1).padStart(2, '0')}-${String(valor.getDate()).padStart(2, '0')}`
  }
  const texto = normalizarTexto(valor)
  const partes = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(texto) || /^(\d{4})-(\d{2})-(\d{2})$/.exec(texto)
  if (!partes) return ''
  const [, a, b, c] = partes
  const ano = texto.includes('/') ? Number(c) : Number(a)
  const mes = Number(b)
  const dia = texto.includes('/') ? Number(a) : Number(c)
  const data = new Date(ano, mes - 1, dia)
  if (data.getFullYear() !== ano || data.getMonth() !== mes - 1 || data.getDate() !== dia) return ''
  return `${ano}-${String(mes).padStart(2, '0')}-${String(dia).padStart(2, '0')}`
}

export const useUploadStore = defineStore('upload', {
  state: () => ({
    arquivo: null,
    dataUpload: null,
    colunas: [],
    dadosOriginais: [],
    dadosTratados: [],
    erros: [],
    carregando: false,
    processado: false,
    importando: false,
    importacaoConcluida: false,
    resultadoImportacao: null,
    erroImportacao: '',
    estatisticas: null,
    clientesAnalisados: [],
    lote: null,
    lotes: [],
    carregandoHistorico: false,
    erroHistorico: ''
  }),

  getters: {
    totalRegistros: (state) => state.dadosOriginais.length,
    totalClientes: (state) => state.estatisticas?.resumo?.clientes ?? state.dadosOriginais.length,
    totalColunas: (state) => state.colunas.length,
    totalErros: (state) => state.erros.length,
    linhasComErro: (state) => new Set(
      state.erros
        .filter((erro) => typeof erro.linha === 'number')
        .map((erro) => erro.linha)
    ).size,
    registrosValidos() {
      return this.estatisticas?.resumo?.clientes ?? this.linhasValidas.length
    },
    registrosComErro() {
      return this.totalRegistros - this.registrosValidos
    },
    errosPorTipo: (state) => {
      const contagem = state.erros.reduce((resultado, erro) => {
        resultado[erro.tipo] = (resultado[erro.tipo] || 0) + 1
        return resultado
      }, {})

      return Object.entries(contagem)
        .map(([tipo, total]) => ({ tipo, total }))
        .sort((a, b) => b.total - a.total || a.tipo.localeCompare(b.tipo))
    },
    linhasValidas: (state) => {
      if (state.estatisticas) return state.clientesAnalisados
      if (state.erros.some(erro => erro.linha === 'Cabeçalho' || erro.linha === 'Arquivo')) return []
      const linhasInvalidas = new Set(
        state.erros
          .filter((erro) => typeof erro.linha === 'number')
          .map((erro) => erro.linha)
      )

      return state.dadosTratados.filter((linha, indice) =>
        !linhasInvalidas.has(state.dadosOriginais[indice]?.numero_linha)
      )
    },
    clientesNivelA() { return this.estatisticas?.porNivel?.find(item => item.categoria === 'A')?.clientes ?? this.linhasValidas.filter((cliente) => cliente.nivel_cliente === 'A').length },
    clientesNivelB() { return this.estatisticas?.porNivel?.find(item => item.categoria === 'B')?.clientes ?? this.linhasValidas.filter((cliente) => cliente.nivel_cliente === 'B').length },
    clientesNivelC() { return this.estatisticas?.porNivel?.find(item => item.categoria === 'C')?.clientes ?? this.linhasValidas.filter((cliente) => cliente.nivel_cliente === 'C').length },
    faturamentoMedio() {
      if (this.estatisticas) return this.estatisticas.resumo.media
      const valores = this.linhasValidas.map((cliente) => Number(cliente.faturamento) || 0)
      return valores.length ? valores.reduce((total, valor) => total + valor, 0) / valores.length : 0
    },
    segmentos() {
      if (this.estatisticas) return Object.fromEntries(this.estatisticas.porSegmento.map(item => [item.categoria, item.clientes]))
      return this.linhasValidas.reduce((resultado, cliente) => {
      const segmento = cliente.segmento || 'Não informado'
      resultado[segmento] = (resultado[segmento] || 0) + 1
      return resultado
    }, {}) },
    temDados: (state) => state.processado,
    temResultado: (state) => state.processado
  },

  actions: {
    aplicarLote(lote) {
      this.lote = lote
      this.arquivo = null
      this.dataUpload = new Date(lote.criadoEm)
      this.dadosOriginais = lote.originais || []
      this.colunas = Object.keys(this.dadosOriginais[0] || {}).filter(chave => chave !== 'numero_linha')
      this.erros = lote.erros || []
      const limpos = new Map((lote.linhas || []).map(linha => [linha.codigo_cliente.toUpperCase(), linha]))
      this.dadosTratados = this.dadosOriginais.map(original => {
        const limpo = limpos.get(String(original.codigo_cliente).trim().toUpperCase())
        return limpo ? { ...original, ...limpo, cliente: limpo.nome_cliente, faturamento: limpo.faturamento_anual,
          servicos_contratados: limpo.servicos_contratados.join(';') } : this.tratarLinha(original)
      })
      this.estatisticas = lote.estatisticas
      this.clientesAnalisados = this.dadosTratados.filter(linha => limpos.has(String(linha.codigo_cliente).trim().toUpperCase()))
      this.processado = true
      this.importacaoConcluida = true
      this.erroImportacao = ''
      this.resultadoImportacao = { importados: lote.validas, recebidos: lote.recebidas }
    },

    async carregarLotes() {
      this.erroHistorico = ''
      this.carregandoHistorico = true
      try {
        const { data } = await api.get('/api/dashboard/lotes')
        this.lotes = data
        return true
      } catch (erro) {
        this.erroHistorico = erro.response?.data?.mensagem || 'Não foi possível carregar o histórico. Tente novamente.'
        return false
      } finally { this.carregandoHistorico = false }
    },

    async carregarLote(id) {
      this.erroHistorico = ''
      this.carregandoHistorico = true
      try {
        const { data } = await api.get('/api/dashboard', { params: id ? { loteId: id } : {} })
        if (data.id) this.aplicarLote(data)
        return true
      } catch (erro) {
        this.erroHistorico = erro.response?.data?.mensagem || 'Não foi possível abrir o lote. Tente novamente.'
        return false
      } finally { this.carregandoHistorico = false }
    },

    adicionarErro({ linha = 'Arquivo', campo = 'arquivo', tipo, descricao, valor = '' }) {
      this.erros.push({
        id: `${linha}-${campo}-${tipo}-${this.erros.length}`,
        linha,
        campo: rotulos[campo] || campo,
        tipo,
        descricao,
        valor
      })
    },

    selecionarArquivo(file) {
      this.arquivo = file
      this.dataUpload = null
      this.colunas = []
      this.dadosOriginais = []
      this.dadosTratados = []
      this.erros = []
      this.processado = false
      this.importacaoConcluida = false
      this.resultadoImportacao = null
      this.erroImportacao = ''
      this.estatisticas = null
      this.clientesAnalisados = []
      this.lote = null
    },

    validarArquivo() {
      if (!this.arquivo) {
        this.adicionarErro({
          tipo: 'Arquivo não selecionado',
          descricao: 'Selecione uma planilha antes de processar.'
        })
        return false
      }

      const extensoesPermitidas = ['.xlsx', '.xls', '.csv']
      const arquivoValido = extensoesPermitidas.some((extensao) =>
        this.arquivo.name.toLowerCase().endsWith(extensao)
      )

      if (!arquivoValido) {
        this.adicionarErro({
          tipo: 'Formato inválido',
          descricao: 'Use um arquivo XLSX, XLS ou CSV.'
        })
        return false
      }

      if (this.arquivo.size > 10 * 1024 * 1024) {
        this.adicionarErro({ tipo: 'Arquivo muito grande', descricao: 'O limite é de 10 MB por arquivo.' })
        return false
      }

      return true
    },

    montarMapaDeColunas(colunas) {
      const normalizadas = new Map(colunas.map((coluna) => [normalizarChave(coluna), coluna]))

      return Object.fromEntries(Object.entries(ALIASES_DE_COLUNA).map(([campo, aliases]) => {
        const encontrada = aliases
          .map((alias) => normalizadas.get(normalizarChave(alias)))
          .find(Boolean)
        return [campo, encontrada]
      }))
    },

    validarLinha(linha, numeroLinha, mapaColunas) {
      const dados = {}

      Object.entries(mapaColunas).forEach(([campo, coluna]) => {
        dados[campo] = coluna ? linha[coluna] : ''
      })

      CAMPOS_OBRIGATORIOS.forEach((campo) => {
        if (!normalizarTexto(dados[campo])) {
          this.adicionarErro({
            linha: numeroLinha,
            campo,
            tipo: 'Campo obrigatório vazio',
            descricao: 'Este campo é obrigatório e não foi preenchido.'
          })
        }
      })

      Object.entries(dados).forEach(([campo, valor]) => {
        if (valor !== null && valor !== undefined && String(valor) !== String(valor).trim()) {
          this.adicionarErro({
            linha: numeroLinha,
            campo,
            tipo: 'Espaços desnecessários',
            descricao: 'Há espaços no início ou no fim do valor.',
            valor
          })
        }
      })

      const limites = { codigo_cliente: 30, nome_cliente: 150, consultor: 120, segmento: 100, cidade: 100, servicos_contratados: 2000 }
      Object.entries(limites).forEach(([campo, limite]) => {
        if (normalizarTexto(dados[campo]).length > limite) this.adicionarErro({ linha: numeroLinha, campo,
          tipo: 'Texto acima do limite', descricao: `Use no máximo ${limite} caracteres.`, valor: dados[campo] })
      })

      const email = normalizarTexto(dados.email)
      if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'email',
          tipo: 'E-mail inválido',
          descricao: 'Informe um e-mail no formato nome@dominio.com.',
          valor: email
        })
      }

      const codigo = normalizarTexto(dados.codigo_cliente)
      if (codigo && !/^[A-Za-z0-9_-]+$/.test(codigo)) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'codigo_cliente',
          tipo: 'Fora do padrão',
          descricao: 'O código deve usar apenas letras, números, hífen ou sublinhado.',
          valor: codigo
        })
      }

      const nivel = normalizarTexto(dados.nivel_cliente).toUpperCase()
      if (nivel && !['A', 'B', 'C'].includes(nivel)) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'nivel_cliente',
          tipo: 'Fora do padrão',
          descricao: 'O nível do cliente deve ser A, B ou C.',
          valor: dados.nivel_cliente
        })
      }

      const faturamento = paraNumero(dados.faturamento_anual)
      if (normalizarTexto(dados.faturamento_anual) && (!Number.isFinite(faturamento) || faturamento <= 0 || faturamento >= 1e16)) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'faturamento_anual',
          tipo: 'Fora do padrão',
          descricao: 'O faturamento deve ser maior que zero e menor que 10 quadrilhões.',
          valor: dados.faturamento_anual
        })
      }

      if (normalizarTexto(dados.data_contratacao) && !dataISO(dados.data_contratacao)) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'data_contratacao',
          tipo: 'Data inválida',
          descricao: 'Informe uma data válida no formato DD/MM/AAAA.',
          valor: dados.data_contratacao
        })
      }

      const uf = normalizarTexto(dados.uf)
      if (uf && !/^[A-Za-z]{2}$/.test(uf)) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'uf',
          tipo: 'UF inválida',
          descricao: 'A UF deve conter duas letras.',
          valor: uf
        })
      }

      const servicos = normalizarTexto(dados.servicos_contratados)
      if (servicos && !servicos.split(';').some((servico) => servico.trim())) {
        this.adicionarErro({
          linha: numeroLinha,
          campo: 'servicos_contratados',
          tipo: 'Serviço inválido',
          descricao: 'Informe pelo menos um serviço contratado.',
          valor: servicos
        })
      }

      ;['nome_cliente', 'consultor', 'segmento'].forEach((campo) => {
        const valor = normalizarTexto(dados[campo])
        if (valor && valor !== textoPadronizado(valor)) {
          this.adicionarErro({
            linha: numeroLinha,
            campo,
            tipo: 'Padronização necessária',
            descricao: 'O texto possui espaçamentos internos inconsistentes.',
            valor: dados[campo]
          })
        }
      })

      return dados
    },

    verificarDuplicidades(registros) {
      const camposParaVerificar = ['codigo_cliente', 'email']

      camposParaVerificar.forEach((campo) => {
        const encontrados = new Map()

        registros.forEach(({ dados, numeroLinha }) => {
          const valor = normalizarChave(dados[campo])
          if (!valor) return
          const linhas = encontrados.get(valor) || []
          linhas.push(numeroLinha)
          encontrados.set(valor, linhas)
        })

        encontrados.forEach((linhas, valor) => {
          if (linhas.length < 2) return
          linhas.forEach((linha) => {
            this.adicionarErro({
              linha,
              campo,
              tipo: 'Registro duplicado',
              descricao: `O valor "${valor}" também aparece na(s) linha(s) ${linhas.filter((item) => item !== linha).join(', ')}.`,
              valor
            })
          })
        })
      })
    },

    tratarLinha(dados) {
      const faturamento = paraNumero(dados.faturamento_anual)
      const segmento = textoPadronizado(dados.segmento)
      const mapaSegmentos = {
        industria: 'Indústria',
        'ind.': 'Indústria',
        comercio: 'Comércio',
        servicos: 'Serviços',
        educacao: 'Educação',
        saude: 'Saúde',
        tecnologia: 'Tecnologia'
      }

      return {
        ...dados,
        codigo_cliente: textoPadronizado(dados.codigo_cliente),
        nome_cliente: textoPadronizado(dados.nome_cliente),
        cliente: textoPadronizado(dados.nome_cliente),
        email: textoPadronizado(dados.email),
        consultor: textoPadronizado(dados.consultor),
        segmento: mapaSegmentos[normalizarChave(segmento)] || segmento,
        nivel_cliente: textoPadronizado(dados.nivel_cliente).toUpperCase(),
        faturamento_anual: faturamento,
        faturamento,
        servicos_contratados: textoPadronizado(dados.servicos_contratados).split(';').map((servico) => servico.trim()).filter(Boolean).join(';'),
        data_contratacao: dataISO(dados.data_contratacao),
        cidade: textoPadronizado(dados.cidade),
        uf: textoPadronizado(dados.uf).toUpperCase()
      }
    },

    async processarPlanilha() {
      this.erros = []
      this.importacaoConcluida = false
      this.resultadoImportacao = null
      this.erroImportacao = ''
      this.estatisticas = null
      this.clientesAnalisados = []
      this.lote = null
      if (!this.validarArquivo()) return

      this.carregando = true
      this.dadosOriginais = []
      this.dadosTratados = []
      this.colunas = []
      this.processado = false

      try {
        const [{ lerPlanilha }, XLSX] = await Promise.all([import('../utils/planilha'), import('xlsx')])
        const buffer = await this.arquivo.arrayBuffer()
        const workbook = lerPlanilha(buffer, this.arquivo.name)
        const primeiraAba = workbook.SheetNames[0]

        if (!primeiraAba) {
          this.adicionarErro({ tipo: 'Planilha vazia', descricao: 'O arquivo não possui nenhuma aba para leitura.' })
          this.processado = true
          return
        }

        const linhas = XLSX.utils.sheet_to_json(workbook.Sheets[primeiraAba], { defval: '' })
        if (linhas.length > 10000) {
          this.adicionarErro({ tipo: 'Limite de registros', descricao: 'Envie no máximo 10.000 registros por importação.' })
          this.processado = true
          return
        }
        if (!linhas.length) {
          this.adicionarErro({ tipo: 'Planilha vazia', descricao: 'A primeira aba não possui registros.' })
          this.processado = true
          return
        }

        this.colunas = Object.keys(linhas[0])
        const mapaColunas = this.montarMapaDeColunas(this.colunas)
        CAMPOS_OBRIGATORIOS.filter((campo) => !mapaColunas[campo]).forEach((campo) => {
          this.adicionarErro({
            linha: 'Cabeçalho',
            campo,
            tipo: 'Coluna obrigatória ausente',
            descricao: `A coluna "${rotulos[campo]}" não foi encontrada na planilha.`
          })
        })

        const registros = linhas.map((linha, indice) => {
          const numeroLinha = typeof linha.__rowNum__ === 'number' ? linha.__rowNum__ + 1 : indice + 2
          const dados = this.validarLinha(linha, numeroLinha, mapaColunas)
          return { dados, numeroLinha }
        })

        this.verificarDuplicidades(registros)
        this.dadosOriginais = registros.map(({ dados, numeroLinha }) => ({ ...dados, numero_linha: numeroLinha }))
        this.dadosTratados = registros.map(({ dados }) => this.tratarLinha(dados))
        this.dataUpload = new Date()
        this.processado = true
      } catch (erro) {
        console.error(erro)
        this.adicionarErro({
          tipo: 'Falha de leitura',
          descricao: 'Não foi possível ler a planilha. Verifique se o arquivo não está corrompido.'
        })
        this.processado = true
      } finally {
        this.carregando = false
      }
    },

    async enviarDadosValidos() {
      if (this.importacaoConcluida) return true
      this.erroImportacao = ''
      this.importacaoConcluida = false
      this.resultadoImportacao = null

      if (!this.dadosOriginais.length || this.erros.some(erro => erro.linha === 'Arquivo')) {
        this.erroImportacao = 'Corrija a estrutura do arquivo antes de enviar os registros.'
        return false
      }

      const payload = this.linhasValidas.map((linha) => ({
        codigoCliente: linha.codigo_cliente,
        nomeCliente: linha.nome_cliente,
        consultor: linha.consultor,
        segmento: linha.segmento,
        nivelCliente: linha.nivel_cliente,
        faturamentoAnual: linha.faturamento,
        servicosContratados: linha.servicos_contratados,
        dataContratacao: linha.data_contratacao,
        cidade: linha.cidade,
        uf: linha.uf
      }))

      this.importando = true

      try {
        const resposta = await api.post('/api/clientes/analisar', {
          arquivoNome: this.arquivo?.name || this.lote?.arquivoNome || 'Planilha',
          recebidas: this.totalRegistros, linhas: payload, erros: this.erros, originais: this.dadosOriginais
        }, { timeout: 150000 })
        const arquivo = this.arquivo
        this.aplicarLote(resposta.data)
        this.arquivo = arquivo
        await this.carregarLotes()
        return true
      } catch (erro) {
        console.error(erro)
        this.erroImportacao = erro.response?.data?.mensagem || erro.response?.data?.message || 'Não foi possível enviar os dados ao servidor. Verifique se o Spring Boot está em execução.'
        return false
      } finally {
        this.importando = false
      }
    }
  }
})

