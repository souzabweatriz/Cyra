import * as XLSX from 'xlsx'

export function lerPlanilha(buffer, nome) {
  if (nome.toLowerCase().endsWith('.csv')) {
    let texto
    try { texto = new TextDecoder('utf-8', { fatal: true }).decode(buffer) }
    catch { texto = new TextDecoder('windows-1252').decode(buffer) }
    return XLSX.read(texto, { type: 'string', raw: true, cellDates: true })
  }
  return XLSX.read(buffer, { cellDates: true })
}
