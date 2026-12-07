<script setup>
import { computed, onMounted, ref } from 'vue'
import api from '../services/api'
const props = defineProps({ indicators: Boolean })
const people = ref([]), portfolios = ref([]), loading = ref(true), error = ref('')
const pending = computed(() => people.value.filter(person => person.status === 'PENDENTE' && person.perfil !== 'ADMIN'))
const ranked = computed(() => people.value.filter(person => person.perfil !== 'ADMIN').map(person => {
  const owned = portfolios.value.filter(portfolio => portfolio.usuarioId === person.id)
  return { ...person, carteiras: owned.length, clientes: owned.reduce((sum, portfolio) => sum + portfolio.validas, 0), recebidas: owned.reduce((sum, portfolio) => sum + portfolio.recebidas, 0) }
}).sort((a, b) => b.clientes - a.clientes || b.carteiras - a.carteiras || a.nome.localeCompare(b.nome)))
const totalClients = computed(() => ranked.value.reduce((sum, person) => sum + person.clientes, 0))
const totalPortfolios = computed(() => ranked.value.reduce((sum, person) => sum + person.carteiras, 0))
const top = computed(() => ranked.value[0])
async function refresh() {
  loading.value = true; error.value = ''
  try {
    const [users, bases] = await Promise.all([api.get('/consultores'), api.get('/api/carteiras')])
    people.value = users.data; portfolios.value = bases.data
  } catch (failure) { error.value = failure.response?.data?.mensagem || 'Não foi possível carregar os dados da equipe.' }
  finally { loading.value = false }
}
onMounted(refresh)
</script>
<template>
  <main class="page"><div class="shell">
    <header><div><p class="eyebrow">GESTÃO DA EQUIPE</p><h1>{{ indicators ? 'Indicadores dos consultores' : 'Visão geral da equipe' }}</h1><p>{{ indicators ? 'Compare as carteiras dos consultores e acompanhe a distribuição de clientes.' : 'Acompanhe quem atende mais clientes e as solicitações aguardando sua decisão.' }}</p></div><button class="ui-btn" :disabled="loading" @click="refresh">Atualizar</button></header>
    <div v-if="loading" class="ui-panel ui-empty" role="status">Carregando equipe e carteiras...</div>
    <p v-else-if="error" class="inline-error" role="alert">{{ error }}</p>
    <template v-else>
      <section class="admin-metrics"><article><span>CONSULTORES</span><strong>{{ ranked.length }}</strong><small>contas cadastradas</small></article><article><span>CLIENTES</span><strong>{{ totalClients.toLocaleString('pt-BR') }}</strong><small>nas carteiras dos consultores</small></article><article><span>CARTEIRAS</span><strong>{{ totalPortfolios }}</strong><small>bases dos consultores</small></article><article><span>AGUARDANDO APROVAÇÃO</span><strong>{{ pending.length }}</strong><small>solicitações para analisar</small></article></section>
      <section v-if="!indicators && pending.length" class="ui-panel pending-panel"><div><h2>Cadastros aguardando aprovação</h2><p>{{ pending.map(person => person.nome).join(', ') }}</p></div><router-link class="ui-btn primary" to="/consultores">Analisar solicitações</router-link></section>
      <section class="ui-panel"><div class="section-heading"><div><h2>{{ indicators ? 'Clientes por consultor' : 'Consultores com mais clientes' }}</h2><p>Totais das carteiras importadas por cada consultor.</p></div><span v-if="top" class="ui-badge">Líder: {{ top.nome }}</span></div>
        <div v-if="!ranked.length" class="ui-empty">Nenhum consultor cadastrado.</div>
        <div v-else class="rank-list"><div v-for="(person, index) in ranked" :key="person.id" class="rank-row"><span class="rank-number">{{ String(index + 1).padStart(2, '0') }}</span><div class="rank-person"><strong>{{ person.nome }}</strong><small>{{ person.carteiras }} {{ person.carteiras === 1 ? 'carteira' : 'carteiras' }} · {{ person.status === 'PENDENTE' ? 'Aguardando aprovação' : person.status === 'RECUSADO' ? 'Recusado' : 'Aprovado' }}</small></div><div class="rank-track"><i :style="{ width: `${top?.clientes ? person.clientes / top.clientes * 100 : 0}%` }"></i></div><strong class="rank-value">{{ person.clientes.toLocaleString('pt-BR') }} <small>clientes</small></strong></div></div>
      </section>
      <section v-if="indicators" class="ui-panel admin-insight"><h2>Leitura da equipe</h2><p v-if="top?.clientes">{{ top.nome }} concentra {{ Math.round(top.clientes / totalClients * 100) }}% dos clientes importados. {{ ranked.filter(person => person.clientes === 0).length }} consultores ainda não têm clientes em suas carteiras.</p><p v-else>A equipe ainda não possui clientes importados.</p><router-link to="/consultores" class="ui-btn">Gerenciar consultores</router-link></section>
    </template>
  </div></main>
</template>
<style scoped>
.admin-metrics{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:14px;margin:22px 0}.admin-metrics article{padding:23px;border:1px solid #ffffff12;border-radius:18px;background:#172136}.admin-metrics span{font-size:10px;letter-spacing:.08em;color:#8094b8}.admin-metrics strong{display:block;margin:12px 0;font-size:30px}.admin-metrics small,.rank-person small{color:#7f92b0}.pending-panel{display:flex;justify-content:space-between;gap:16px;align-items:center;margin-bottom:20px}.pending-panel p{color:#a5b4d1}.rank-list{margin-top:20px}.rank-row{display:grid;grid-template-columns:34px minmax(110px,1fr) minmax(80px,2fr) minmax(95px,auto);gap:18px;align-items:center;padding:15px 0;border-top:1px solid #ffffff0c}.rank-number{color:#8c8fae}.rank-person{min-width:0}.rank-person strong,.rank-person small{display:block;overflow-wrap:anywhere}.rank-person small{margin-top:5px;font-size:11px}.rank-track{height:10px;border-radius:99px;background:#253048;overflow:hidden}.rank-track i{display:block;height:100%;border-radius:99px;background:linear-gradient(90deg,#9387ee,#56c8c5)}.rank-value{text-align:right;white-space:nowrap}.rank-value small{font-weight:400;color:#8194b1}.admin-insight{margin-top:20px}.admin-insight p{color:#a9b7d2;line-height:1.6}@media(max-width:1000px){.admin-metrics{grid-template-columns:repeat(2,minmax(0,1fr))}}@media(max-width:620px){.admin-metrics{gap:8px}.admin-metrics article{padding:16px}.admin-metrics strong{font-size:24px}.pending-panel{display:block}.pending-panel .ui-btn{margin-top:10px}.rank-row{grid-template-columns:26px minmax(0,1fr) auto;gap:10px}.rank-track{grid-column:2/-1;grid-row:2}.rank-value small{display:none}}
</style>
