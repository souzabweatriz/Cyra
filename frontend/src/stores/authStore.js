import { defineStore } from 'pinia'
import api from '../services/api'
import { useUploadStore } from './uploadStore'

function usuarioSalvo() {
  try { return JSON.parse(localStorage.getItem('cyra_usuario') || 'null') }
  catch { localStorage.removeItem('cyra_usuario'); return null }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    usuario: usuarioSalvo(),
    carregando: false,
    perfilVerificadoEm: 0
  }),

  getters: {
    estaLogado: (state) => Boolean(state.token),
    nomeExibicao: (state) => state.usuario?.nome || 'Usuário',
    ehAdmin: (state) => state.usuario?.perfil === 'ADMIN'
  },

  actions: {
    async login(email, senha) {
      this.carregando = true
      try {
        const emailNormalizado = email.trim().toLowerCase()
        const { data } = await api.post('/auth/login', { email: emailNormalizado, senha })
        useUploadStore().$reset()
        this.token = data.token
        this.usuario = { nome: data.nome, perfil: data.perfil, email: emailNormalizado }
        this.perfilVerificadoEm = 0
        localStorage.setItem('token', data.token)
        localStorage.setItem('cyra_usuario', JSON.stringify(this.usuario))
        return this.usuario
      } finally {
        this.carregando = false
      }
    },

    async register(nome, email, senha, dataNascimento, cpf, telefone) {
      return api.post('/auth/register', { nome, email, senha, dataNascimento, cpf, telefone })
    },

    async carregarPerfil() {
      if (!this.token) return null
      const { data } = await api.get('/auth/me', { silencioso: true })
      this.usuario = data
      this.perfilVerificadoEm = Date.now()
      localStorage.setItem('cyra_usuario', JSON.stringify(data))
      return data
    },

    async salvarPerfil(dados) {
      const { data } = await api.put('/auth/me', dados)
      this.usuario = data.usuario
      this.perfilVerificadoEm = Date.now()
      this.token = data.token
      localStorage.setItem('token', data.token)
      localStorage.setItem('cyra_usuario', JSON.stringify(data.usuario))
      return data.usuario
    },

    logout() {
      useUploadStore().$reset()
      this.token = ''
      this.usuario = null
      this.perfilVerificadoEm = 0
      localStorage.removeItem('token')
      localStorage.removeItem('cyra_usuario')
    }
  }
})
