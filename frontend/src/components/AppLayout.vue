<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import Sidebar from './Sidebar.vue'
import { useAuthStore } from '../stores/authStore'
const auth=useAuthStore(), route=useRoute()
const largura=ref(window.innerWidth), menu=ref(false), menuButton=ref(null)
const recolhida=ref(localStorage.getItem('cyra_sidebar') === 'true')
const mobile=computed(()=>largura.value<=900)
const compacta=computed(()=>!mobile.value && recolhida.value)
const nomes={dashboard:'Visão geral',upload:'Importar base',carteiras:'Carteiras e clientes',graficos:'Indicadores',relatorios:'Relatórios',consultores:'Consultores',perfil:'Meu perfil'}
const iniciais=computed(()=>auth.nomeExibicao.split(' ').filter(Boolean).slice(0,2).map(n=>n[0]).join('').toUpperCase())
function resize(){largura.value=window.innerWidth;if(!mobile.value)fechar()}
function toggle(){recolhida.value=!recolhida.value;localStorage.setItem('cyra_sidebar',String(recolhida.value))}
async function abrir(){menu.value=true;await nextTick();document.querySelector('.close-menu')?.focus()}
function fechar(){if(menu.value){menu.value=false;nextTick(()=>menuButton.value?.focus())}}
function teclado(e){if(!menu.value)return;if(e.key==='Escape')fechar();if(e.key==='Tab'){const itens=[...document.querySelectorAll('.cyra-sidebar a,.cyra-sidebar button')];const first=itens[0],last=itens.at(-1);if(e.shiftKey&&document.activeElement===first){e.preventDefault();last?.focus()}else if(!e.shiftKey&&document.activeElement===last){e.preventDefault();first?.focus()}}}
watch(menu,v=>{document.body.style.overflow=v?'hidden':''})
watch(()=>route.fullPath,fechar)
onMounted(()=>{window.addEventListener('resize',resize);window.addEventListener('keydown',teclado)})
onBeforeUnmount(()=>{window.removeEventListener('resize',resize);window.removeEventListener('keydown',teclado);document.body.style.overflow=''})
</script>
<template>
  <div class="app-shell" :class="{compact:compacta}">
    <a href="#conteudo" class="skip-link">Pular para o conteúdo</a>
    <Sidebar :collapsed="compacta" :mobile="mobile" :mobile-open="menu" @toggle="toggle" @close="fechar" />
    <button v-if="menu" class="mobile-backdrop" aria-label="Fechar navegação" @click="fechar"></button>
    <div class="app-content" :inert="mobile && menu"><header class="appbar"><div class="bar-start"><button ref="menuButton" class="mobile-menu" aria-label="Abrir navegação" :aria-expanded="menu" @click="abrir"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6"><path d="M4 6h16M4 12h16M4 18h16" /></svg></button><p><span>Workspace</span><i>/</i>{{ nomes[route.name] || 'Cyra' }}</p></div><router-link to="/perfil" class="account"><span class="role-tag" v-if="auth.ehAdmin">Administrador</span><span class="avatar"><img v-if="auth.usuario?.fotoPerfil" :src="auth.usuario.fotoPerfil" alt=""><template v-else>{{ iniciais }}</template></span><span class="account-name">{{ auth.nomeExibicao }}</span><span class="account-arrow">⌄</span></router-link></header><div id="conteudo" tabindex="-1"><router-view /></div><footer class="app-footer"><span>Cyra · Inteligência que conecta.</span><span>Seu próximo insight começa aqui.</span></footer></div>
  </div>
</template>
<style scoped>
.app-shell{min-height:100vh;background:radial-gradient(ellipse at 0 0,#44327827,transparent 50%),radial-gradient(ellipse at 100% 40%,#1c506c1c,transparent 55%),#090e1b;color:#eef1fa}.app-content{min-width:0;margin-left:272px;transition:margin-left .25s ease}.compact .app-content{margin-left:92px}.appbar{position:sticky;top:0;z-index:30;display:flex;align-items:center;justify-content:space-between;gap:16px;min-height:80px;padding:16px 40px;background:#0b1220ab;border-bottom:1px solid #ffffff08;backdrop-filter:blur(24px)}.bar-start{display:flex;align-items:center;gap:14px;min-width:0}.appbar p{display:flex;gap:14px;align-items:center;color:#c1cae1;font-size:12px;margin:0}.appbar p span{color:#687b9d}.appbar p i{font-style:normal;color:#3f4e6b}.account{display:flex;align-items:center;gap:10px;color:#b7c4df;text-decoration:none;font-size:12px;min-width:0}.account-name{max-width:160px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.role-tag{padding:5px 9px;border:1px solid #a99cff24;border-radius:7px;background:#a99cff0c;color:#bdb2ff;font-size:10px;margin-right:10px}.avatar{display:grid;place-items:center;width:34px;height:34px;border:1px solid #a6a0f43b;border-radius:11px;background:linear-gradient(135deg,#7a6ac436,#488da12b);color:#ddd7ff;font-weight:600}.account-arrow{color:#7888a7}.mobile-menu{display:none}.mobile-backdrop{position:fixed;inset:0;z-index:50;border:0;background:#050919a6;backdrop-filter:blur(5px)}.app-footer{display:flex;justify-content:space-between;gap:16px;padding:20px 40px 28px;font-size:10px;color:#566989}.skip-link{position:fixed;top:-100px;left:20px;z-index:100;padding:12px;background:#8271de;color:white;border-radius:8px}.skip-link:focus{top:15px}@media(max-width:1100px){.appbar{padding:15px 26px}.role-tag{display:none}}@media(max-width:900px){.app-content,.compact .app-content{margin-left:0}.appbar{min-height:70px;padding:14px 22px}.mobile-menu{display:grid;place-items:center;flex:0 0 34px;height:34px;padding:7px;border:1px solid #ffffff16;border-radius:10px;background:#ffffff05;color:#c4cce1}.mobile-menu svg{width:20px}.app-footer{padding:20px 22px}.account-name{max-width:140px}}@media(max-width:520px){.appbar{padding:12px 16px}.account-name,.account-arrow,.appbar p span,.appbar p i{display:none}.appbar p{font-size:11px}.app-footer span:last-child{display:none}.app-footer{padding:18px 16px}}@media(prefers-reduced-motion:reduce){.app-content{transition:none}}
</style>
