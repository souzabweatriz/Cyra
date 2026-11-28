import { defineStore } from 'pinia'
import api from '../services/api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    usuario: JSON.parse(localStorage.getItem('cyra_usuario') || 'null'),
    carregando: false
  }),

  getters: {
    isAuthenticated: (state) => Boolean(state.token),
    estaLogado: (state) => Boolean(state.token),
    nomeExibicao: (state) => state.usuario?.nome || 'Usuário'
  },

  actions: {
    async login(email, senha) {
      this.carregando = true
      try {
        const { data } = await api.post('/auth/login', {
          email: email.trim().toLowerCase(),
          senha
        })
        this.token = data.token
        this.usuario = {
          nome: data.nome,
          perfil: data.perfil,
          email: email.trim().toLowerCase()
        }
        localStorage.setItem('token', this.token)
        localStorage.setItem('cyra_usuario', JSON.stringify(this.usuario))
        return this.usuario
      } finally {
        this.carregando = false
      }
    },

    async register(nome, email, senha) {
      return api.post('/auth/register', { nome, email, senha })
    },

    async carregarPerfil() {
      if (!this.token) return null
      const { data } = await api.get('/auth/me')
      this.usuario = data
      localStorage.setItem('cyra_usuario', JSON.stringify(data))
      return data
    },

    logout() {
      this.token = ''
      this.usuario = null
      localStorage.removeItem('token')
      localStorage.removeItem('cyra_usuario')
    }
  }
})
