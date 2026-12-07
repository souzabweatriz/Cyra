<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
const props=defineProps({titulo:String,busy:Boolean})
const emit=defineEmits(['close']), dialog=ref(null)
let anterior
function teclado(e){if(e.key==='Escape'&&!props.busy)emit('close');if(e.key==='Tab'){const itens=[...dialog.value.querySelectorAll('button:not(:disabled),input,select,textarea,a[href]')];if(!itens.length)return;const primeiro=itens[0],ultimo=itens.at(-1);if(e.shiftKey&&document.activeElement===primeiro){e.preventDefault();ultimo.focus()}else if(!e.shiftKey&&document.activeElement===ultimo){e.preventDefault();primeiro.focus()}}}
onMounted(async()=>{anterior=document.activeElement;window.addEventListener('keydown',teclado);await nextTick();dialog.value.querySelector('input,button')?.focus()})
onBeforeUnmount(()=>{window.removeEventListener('keydown',teclado);anterior?.focus()})
</script>
<template><Teleport to="body"><div class="ui-modal-backdrop" @click.self="!busy && emit('close')"><section ref="dialog" class="ui-modal" role="dialog" aria-modal="true" :aria-label="titulo"><div class="section-heading"><h2>{{ titulo }}</h2><button class="ui-btn" aria-label="Fechar diálogo" :disabled="busy" @click="emit('close')">×</button></div><slot /></section></div></Teleport></template>
