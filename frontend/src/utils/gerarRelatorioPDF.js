
import { jsPDF } from 'jspdf'
import autoTable from 'jspdf-autotable'

function texto(valor) {
  if (valor === null || valor === undefined) return ''
  if (valor instanceof Date) {
    return valor.toLocaleDateString('pt-BR')
  }
  return String(valor)
}

function prepararTexto(valor) {
  return texto(valor)
    .replace(/\r\n/g, '\n')
    .replace(/[\u0000-\u0008\u000B-\u001F]/g, ' ')
}

function nomeSeguro(nome) {
  return (nome || 'planilha')
    .replace(/\.[^.]+$/, '')
    .replace(/[\\/:*?"<>|]/g, '_')
    .slice(0, 80)
}

function titulo(doc, nomeArquivo) {
  const largura = doc.internal.pageSize.getWidth()

  doc.setFillColor(17, 23, 36)
  doc.rect(0, 0, largura, 34, 'F')

  doc.setTextColor(255, 255, 255)
  doc.setFont('helvetica', 'bold')
  doc.setFontSize(19)
  doc.text('CYRA', 14, 15)

  doc.setFont('helvetica', 'normal')
  doc.setFontSize(10)
  doc.setTextColor(180, 194, 219)
  doc.text('Relatorio de importacao de dados', 14, 23)

  doc.setTextColor(60, 70, 90)
  doc.setFontSize(9)
  doc.text(
    `Arquivo: ${prepararTexto(nomeArquivo)}`,
    14,
    43,
    { maxWidth: largura - 28 }
  )

  doc.text(
    `Gerado em: ${new Date().toLocaleString('pt-BR')}`,
    14,
    50
  )
}

function adicionarTabela(doc, cabecalho, linhas, inicioY = 25) {
  autoTable(doc, {
    startY: inicioY,
    head: [cabecalho.map(prepararTexto)],
    body: linhas.map(linha => linha.map(prepararTexto)),
    theme: 'grid',
    margin: {
      top: 18,
      right: 12,
      bottom: 17,
      left: 12
    },
    styles: {
      font: 'helvetica',
      fontSize: 8,
      textColor: [45, 55, 70],
      lineColor: [224, 230, 238],
      lineWidth: 0.15,
      cellPadding: 3,
      overflow: 'linebreak',
      valign: 'top'
    },
    headStyles: {
      fillColor: [49, 75, 135],
      textColor: [255, 255, 255],
      fontStyle: 'bold'
    },
    alternateRowStyles: {
      fillColor: [245, 248, 252]
    },
    horizontalPageBreak: true,
    horizontalPageBreakBehaviour: 'afterAllRows',
    rowPageBreak: 'auto',
    showHead: 'everyPage'
  })
}

function adicionarRodapes(doc) {
  const paginas = doc.internal.getNumberOfPages()

  for (let pagina = 1; pagina <= paginas; pagina++) {
    doc.setPage(pagina)

    const largura = doc.internal.pageSize.getWidth()
    const altura = doc.internal.pageSize.getHeight()

    doc.setDrawColor(220, 225, 235)
    doc.line(12, altura - 13, largura - 12, altura - 13)

    doc.setFontSize(8)
    doc.setTextColor(125, 135, 150)

    doc.text('Cyra | Analise da carteira', 12, altura - 8)
    doc.text(
      `Pagina ${pagina} de ${paginas}`,
      largura - 12,
      altura - 8,
      { align: 'right' }
    )
  }
}

export async function gerarRelatorioPDF(upload) {
  if (!upload.temResultado) {
    throw new Error('Processe a planilha antes de gerar o PDF.')
  }

  const arquivo = upload.arquivo || { name: upload.lote?.arquivoNome || 'Planilha' }

  const doc = new jsPDF({
    orientation: 'landscape',
    unit: 'mm',
    format: 'a4'
  })

  titulo(doc, arquivo.name)

  // RESUMO DA IMPORTACAO

  doc.setTextColor(35, 45, 65)
  doc.setFont('helvetica', 'bold')
  doc.setFontSize(14)
  doc.text('Resumo da validacao', 14, 64)

  const status = upload.importacaoConcluida
    ? 'Importacao e analise salvas'
    : upload.erroImportacao
      ? 'Falha no envio ao Spring Boot'
      : 'Envio nao confirmado'

  adicionarTabela(
    doc,
    ['Indicador', 'Resultado'],
    [
      ['Total de registros analisados', upload.totalRegistros],
      ['Registros validos', upload.registrosValidos],
      ['Registros com erro', upload.registrosComErro],
      ['Ocorrencias de validacao', upload.totalErros],
      ['Status da importacao', status]
    ],
    70
  )

  if (upload.estatisticas) {
    const estatisticas = upload.estatisticas
    const resumo = estatisticas.resumo
    const moeda = valor => Number(valor || 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' })
    doc.addPage()
    doc.setFontSize(15)
    doc.text('Analise estatistica da carteira', 14, 17)
    adicionarTabela(doc, ['Indicador', 'Resultado'], [
      ['Faturamento total', moeda(resumo.faturamentoTotal)], ['Media', moeda(resumo.media)],
      ['Mediana', moeda(resumo.mediana)], ['Desvio padrao', moeda(resumo.desvioPadrao)],
      ['Minimo', moeda(resumo.minimo)], ['Maximo', moeda(resumo.maximo)],
      ['Amplitude', moeda(resumo.amplitude)], ['Coeficiente de variacao', `${resumo.coeficienteVariacao.toFixed(2)}%`],
      ['Primeiro quartil', moeda(resumo.quartis.q1)], ['Terceiro quartil', moeda(resumo.quartis.q3)],
      ['Servicos contratados', resumo.servicosContratados], ['Segmento mais frequente', resumo.modaSegmento],
      ['Nivel mais frequente', resumo.modaNivel], ['Servico mais frequente', resumo.modaServico],
      ['Correlacao de Pearson: servicos x faturamento', estatisticas.correlacaoServicosFaturamento.coeficiente ?? 'Nao estimavel'],
      ['Valor p da correlacao', estatisticas.correlacaoServicosFaturamento.pValor ?? 'Nao estimavel']
    ], 25)
    doc.addPage()
    doc.text('Insights da base', 14, 17)
    adicionarTabela(doc, ['Leitura dos indicadores'], estatisticas.insights.map(insight => [insight]), 25)
    for (const [nome, chave] of [['Segmentos','porSegmento'],['Niveis','porNivel'],['Consultores','porConsultor'],['Servicos','porServico']]) {
      doc.addPage(); doc.text(nome, 14, 17)
      adicionarTabela(doc, ['Categoria','Clientes','Faturamento anual'], estatisticas[chave].map(item => [item.categoria,item.clientes,item.faturamento == null ? '—' : moeda(item.faturamento)]),25)
    }
    doc.addPage(); doc.text('Contratacoes por mes', 14, 17)
    adicionarTabela(doc, ['Mes','Contratacoes'], estatisticas.porMes.map(item => [item.mes,item.clientes]),25)
    doc.addPage(); doc.text('Maiores faturamentos', 14, 17)
    adicionarTabela(doc, ['Codigo','Cliente','Faturamento anual'], estatisticas.topClientes.map(item => [item.codigo,item.nome,moeda(item.faturamento)]),25)
  }

  // ERROS POR TIPO

  if (upload.errosPorTipo?.length) {
    doc.addPage()

    doc.setFont('helvetica', 'bold')
    doc.setFontSize(15)
    doc.setTextColor(35, 45, 65)
    doc.text('Erros por tipo', 14, 17)

    adicionarTabela(
      doc,
      ['Tipo de erro', 'Quantidade'],
      upload.errosPorTipo.map(item => [
        item.tipo,
        item.total
      ]),
      24
    )
  }

  // DETALHAMENTO DOS ERROS

  if (upload.erros?.length) {
    doc.addPage()

    doc.setFont('helvetica', 'bold')
    doc.setFontSize(15)
    doc.setTextColor(35, 45, 65)
    doc.text('Detalhamento das ocorrencias', 14, 17)

    adicionarTabela(
      doc,
      ['Linha', 'Campo', 'Tipo', 'Descricao'],
      upload.erros.map(erro => [
        erro.linha,
        erro.campo,
        erro.tipo,
        erro.descricao
      ]),
      24
    )
  }

  adicionarRodapes(doc)

  const nomePDF = `Cyra_${nomeSeguro(arquivo.name)}.pdf`

  doc.save(nomePDF)

  return nomePDF
}
