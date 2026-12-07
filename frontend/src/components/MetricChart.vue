<script setup>
import { computed } from 'vue'
const props = defineProps({ titulo: String, itens: { type: Array, default: () => [] }, campo: { type: String, default: 'clientes' }, moeda: Boolean })
const maximo = computed(() => Math.max(1, ...props.itens.map(item => Number(item[props.campo]))))
const cores = ['#5878e8','#31c7b2','#9877e8','#41c98a','#f0b34a']
const formatar = valor => props.moeda ? new Intl.NumberFormat('pt-BR', { style:'currency', currency:'BRL' }).format(valor || 0) : Number(valor || 0).toLocaleString('pt-BR')
</script>
<template><section class="chart"><h2>{{ titulo }}</h2><p v-if="!itens.length">Nenhum dado disponível para este indicador.</p><div v-for="(item,i) in itens" :key="item.categoria || item.mes" class="row"><span>{{ item.categoria || item.mes }}</span><div class="track"><i :style="{width:`${Number(item[campo])/maximo*100}%`,background:cores[i%cores.length]}"></i></div><strong>{{ formatar(item[campo]) }}</strong></div></section></template>
<style scoped>
.chart{padding:27px;border:1px solid #242e40;background:#111724;border-radius:16px;color:#eef1fa;min-width:0}.chart h2{margin:0 0 24px;font-size:18px}.chart p{color:#929aae;font-size:13px}.row{display:grid;grid-template-columns:minmax(80px,1fr) 2fr minmax(70px,1fr);align-items:center;gap:12px;margin:18px 0;font-size:12px}.row span{overflow-wrap:anywhere}.track{height:11px;border-radius:99px;background:#1c2639;overflow:hidden}.track i{display:block;height:100%;border-radius:99px}.row strong{text-align:right;font-size:12px;font-variant-numeric:tabular-nums}@media(max-width:600px){.chart{padding:20px}.row{grid-template-columns:1fr 1fr}.track{grid-row:2;grid-column:1/-1}}
</style>
