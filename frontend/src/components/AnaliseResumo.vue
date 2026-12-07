<script setup>
import { useUploadStore } from '../stores/uploadStore'
const upload = useUploadStore()
const moeda = valor => new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(valor || 0)
const numero = valor => Number(valor || 0).toLocaleString('pt-BR', { maximumFractionDigits: 2 })
</script>
<template>
  <section v-if="upload.estatisticas" class="analysis">
    <h2>Análise da carteira</h2><p>Uma leitura completa dos resultados da carteira selecionada.</p>
    <div class="stats">
      <article v-for="[nome, valor] in [['Faturamento total',moeda(upload.estatisticas.resumo.faturamentoTotal)],['Média',moeda(upload.estatisticas.resumo.media)],['Mediana',moeda(upload.estatisticas.resumo.mediana)],['Desvio padrão',moeda(upload.estatisticas.resumo.desvioPadrao)],['Mínimo',moeda(upload.estatisticas.resumo.minimo)],['Máximo',moeda(upload.estatisticas.resumo.maximo)],['Amplitude',moeda(upload.estatisticas.resumo.amplitude)],['Coeficiente de variação',numero(upload.estatisticas.resumo.coeficienteVariacao)+'%'],['Primeiro quartil',moeda(upload.estatisticas.resumo.quartis.q1)],['Terceiro quartil',moeda(upload.estatisticas.resumo.quartis.q3)],['Serviços contratados',numero(upload.estatisticas.resumo.servicosContratados)],['Segmento mais frequente',upload.estatisticas.resumo.modaSegmento || '—']]" :key="nome"><span>{{ nome }}</span><strong>{{ valor }}</strong></article>
    </div>
    <h3>Insights da base</h3>
    <ul><li v-for="insight in upload.estatisticas.insights" :key="insight">{{ insight }}</li></ul>
    <p v-if="!upload.estatisticas.resumo.clientes">A importação não tem registros válidos para análise.</p>
    <h3>Maiores faturamentos</h3>
    <div class="scroll"><table><thead><tr><th>Código</th><th>Cliente</th><th>Faturamento anual</th></tr></thead><tbody><tr v-for="cliente in upload.estatisticas.topClientes" :key="cliente.codigo"><td>{{ cliente.codigo }}</td><td>{{ cliente.nome }}</td><td>{{ moeda(cliente.faturamento) }}</td></tr></tbody></table></div>
  </section>
</template>
<style scoped>
.analysis{margin-top:24px;padding:27px;border:1px solid #242e40;border-radius:16px;background:#111724;color:#eef1fa}.analysis h2{margin:0;font-size:19px}.analysis>p{color:#929aae;font-size:13px}.stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(185px,1fr));gap:12px;margin:22px 0}.stats article{padding:17px;background:#171f2f;border:1px solid #29354c;border-radius:10px}.stats span{display:block;color:#929aae;font-size:12px}.stats strong{display:block;margin-top:10px;font-size:20px}.analysis h3{font-size:16px;margin-top:28px}.analysis ul{list-style:none;padding:0}.analysis li{padding:13px 16px;margin:9px 0;background:#172442;border:1px solid #314d76;border-radius:8px;font-size:13px;line-height:1.65;color:#ccd8eb}.scroll{overflow:auto}table{width:100%;border-collapse:collapse;text-align:left;font-size:13px}th,td{padding:13px;border-bottom:1px solid #29354c}th{color:#929aae;font-size:11px}
</style>
