import { defineStore } from 'pinia'
let proximoId = 0
export const useToastStore = defineStore('toasts', {
  state: () => ({ mensagens: [] }),
  actions: {
    remover(id) { this.mensagens = this.mensagens.filter(m => m.id !== id) },
    mostrar(texto, tipo = 'success') {
      const id = ++proximoId
      this.mensagens = [...this.mensagens.slice(-3), { id, texto, tipo }]
      setTimeout(() => this.remover(id), tipo === 'error' ? 8000 : 5000)
    },
    success(texto) { this.mostrar(texto) },
    error(texto) { this.mostrar(texto, 'error') },
    info(texto) { this.mostrar(texto, 'info') }
  }
})
