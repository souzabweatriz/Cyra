import axios from 'axios'
import { useToastStore } from '../stores/toastStore'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080',
  headers: {
    'Content-Type': 'application/json'
  }
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  const acessoPublico = ['/auth/login', '/auth/register'].includes(config.url)
  if (token && !acessoPublico) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (!error.config?.silencioso) {
      const dados = error.response?.data
      const mensagem = Object.values(dados?.campos || {}).join(' ') || dados?.mensagem || 'Não foi possível acessar o servidor. Tente novamente.'
      useToastStore().error(mensagem)
    }
    if (error.response?.status === 401 && localStorage.getItem('token') && !error.config?.url?.startsWith('/auth/login')) {
      localStorage.removeItem('token')
      localStorage.removeItem('cyra_usuario')
      window.location.assign('/login')
    }
    return Promise.reject(error)
  }
)

export default api
