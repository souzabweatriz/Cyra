<script setup>
import { onMounted } from 'vue'
import { useUploadStore } from '../stores/uploadStore'
const upload = useUploadStore()
onMounted(async () => {
  await upload.carregarLotes()
  if (!upload.processado && upload.lotes.length) await upload.carregarLote()
})
const data = valor => new Date(valor).toLocaleString('pt-BR')
</script>
<template>
  <section class="history" aria-label="Histórico de importações">
    <label>BASE ANALISADA
      <select :value="upload.lote?.id || ''" :disabled="upload.carregandoHistorico || upload.importando" @change="upload.carregarLote($event.target.value)">
        <option value="" disabled>{{ upload.processado && !upload.lote ? 'Validação local — ainda não salva' : 'Selecione uma importação' }}</option>
        <option v-for="lote in upload.lotes" :key="lote.id" :value="lote.id">{{ lote.arquivoNome }} · {{ data(lote.criadoEm) }} · {{ lote.validas }}/{{ lote.recebidas }} válidos</option>
      </select>
    </label>
    <button type="button" :disabled="upload.carregandoHistorico" @click="upload.carregarLotes">{{ upload.carregandoHistorico ? 'Carregando...' : 'Atualizar histórico' }}</button>
    <p v-if="upload.erroHistorico" role="alert">{{ upload.erroHistorico }}</p>
    <p v-else-if="!upload.lotes.length && !upload.carregandoHistorico">Nenhuma importação salva. <router-link to="/upload">Importar base</router-link></p>
  </section>
</template>
<style scoped>
.history{display:flex;flex-wrap:wrap;align-items:end;gap:12px;border:1px solid #242e40;background:#111724;padding:16px;border-radius:14px;margin:24px 0;color:#929aae}.history label{flex:1;min-width:0;font:10px monospace;letter-spacing:.12em}.history select{display:block;width:100%;margin-top:9px;border:1px solid #303a50;border-radius:8px;background:#191f2e;color:#eef1fa;padding:11px;font:13px system-ui;letter-spacing:normal}.history button{border:1px solid #43557c;border-radius:8px;background:#172442;color:#d4def5;padding:11px;cursor:pointer}.history p{width:100%;font-size:13px;margin:0}.history a{color:#69d6c3}.history button:disabled{opacity:.5}@media(max-width:600px){.history{display:block}.history button{margin-top:12px}}
</style>
