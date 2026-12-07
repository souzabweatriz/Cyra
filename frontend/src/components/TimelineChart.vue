<script setup>
import { computed } from 'vue'
const props=defineProps({itens:{type:Array,default:()=>[]}})
const max=computed(()=>Math.max(1,...props.itens.map(m=>m.clientes)))
const pontos=computed(()=>props.itens.map((m,i)=>({x:40+i*620/Math.max(props.itens.length-1,1),y:185-m.clientes/max.value*140,...m})))
const linha=computed(()=>pontos.value.map(p=>`${p.x},${p.y}`).join(' '))
const area=computed(()=>pontos.value.length?`40,205 ${linha.value} ${pontos.value.at(-1).x},205`:'')
</script>
<template><section class="ui-panel timeline"><div class="section-heading"><div><h2>Contratações por mês</h2><p>O ritmo de crescimento da sua carteira.</p></div><span class="ui-badge"><i></i> Contratações</span></div><div v-if="itens.length" class="timeline-scroll"><svg viewBox="0 0 700 260" role="img" aria-label="Contratações por mês"><defs><linearGradient id="timeline-fill" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stop-color="#a395e8" stop-opacity=".22"/><stop offset="100%" stop-color="#a395e8" stop-opacity="0"/></linearGradient></defs><g v-for="i in 4" :key="i"><line x1="40" :y1="45+(i-1)*53.3" x2="660" :y2="45+(i-1)*53.3" stroke="#ffffff08" stroke-dasharray="3 5"/><text x="25" :y="49+(i-1)*53.3" fill="#587194" font-size="9" text-anchor="end">{{ Math.round(max*(4-i)/3) }}</text></g><polygon :points="area" fill="url(#timeline-fill)"/><polyline :points="linha" fill="none" stroke="#a89ae2" stroke-width="2.5" stroke-linejoin="round"/><g v-for="(p,i) in pontos" :key="p.mes"><circle :cx="p.x" :cy="p.y" r="4" fill="#1a2236" stroke="#b3a5ef" stroke-width="2"><title>{{ p.mes }}: {{ p.clientes }} contratações</title></circle><text v-if="itens.length<=12||i%Math.ceil(itens.length/10)===0" :x="p.x" y="235" fill="#7289aa" font-size="9" text-anchor="middle">{{ p.mes.slice(5)+'/'+p.mes.slice(2,4) }}</text></g></svg></div><div v-else class="ui-empty">Importe uma carteira para acompanhar as contratações.</div></section></template>
<style scoped>
.timeline{min-width:0}.timeline .section-heading{align-items:start}.timeline .section-heading p{font-size:11px}.ui-badge i{display:block;width:5px;height:5px;background:#a497df;border-radius:50%}.timeline-scroll{min-width:0;overflow:auto;margin-top:20px}.timeline svg{display:block;width:100%;min-width:400px;height:245px}@media(max-width:600px){.timeline svg{height:210px}.timeline .ui-badge{display:none}}
</style>
