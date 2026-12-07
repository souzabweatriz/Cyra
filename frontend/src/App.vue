<script setup>
import ToastHost from './components/ToastHost.vue'
</script>
<template>
  <div class="route-spinner" role="status" aria-label="Carregando página"></div>
  <router-view />
  <ToastHost />
</template>
