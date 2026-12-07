<script setup>
import { useToastStore } from '../stores/toastStore'
const toast = useToastStore()
</script>
<template>
  <div class="toast-host" aria-live="polite" aria-label="Notificações">
    <TransitionGroup name="toast">
      <div v-for="m in toast.mensagens" :key="m.id" class="toast-message" :class="m.tipo" :role="m.tipo === 'error' ? 'alert' : 'status'">
        <span class="toast-symbol">{{ m.tipo === 'success' ? '✓' : m.tipo === 'error' ? '!' : 'i' }}</span>
        <div><strong>{{ m.tipo === 'success' ? 'Tudo certo' : m.tipo === 'error' ? 'Não foi possível concluir' : 'Aviso' }}</strong><p>{{ m.texto }}</p></div>
        <button type="button" aria-label="Fechar notificação" @click="toast.remover(m.id)">×</button>
      </div>
    </TransitionGroup>
  </div>
</template>
<style scoped>
.toast-host{position:fixed;right:24px;bottom:24px;z-index:2000;display:grid;gap:12px;width:min(420px,calc(100vw - 32px));pointer-events:none}.toast-message{pointer-events:auto;display:flex;align-items:start;gap:12px;padding:18px;border:1px solid #ffffff24;border-radius:18px;background:#18253deb;backdrop-filter:blur(24px);box-shadow:0 18px 55px #0006;color:#eff3ff}.toast-symbol{flex:0 0 28px;display:grid;place-items:center;height:28px;border-radius:9px;background:#37cba329;color:#66e3c3;font-weight:800}.error .toast-symbol{background:#ed759b26;color:#ffa0b8}.info .toast-symbol{color:#b4b8ff;background:#9995ff24}.toast-message strong{font-size:13px}.toast-message p{margin:5px 0 0;font-size:13px;line-height:1.5;color:#c2cde2}.toast-message button{margin-left:auto;border:0;background:none;color:#aebbd2;font-size:22px;line-height:1;padding:3px}.toast-enter-active,.toast-leave-active{transition:opacity .2s,transform .2s}.toast-enter-from,.toast-leave-to{opacity:0;transform:translateY(15px)}@media(max-width:600px){.toast-host{right:16px;bottom:16px}}
</style>
