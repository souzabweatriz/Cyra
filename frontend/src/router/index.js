import { createRouter, createWebHistory } from 'vue-router'

import HomeView from '../views/HomeView.vue'
const LoginView = () => import('../views/LoginView.vue')
const DashboardView = () => import('../views/DashboardView.vue')
const UploadView = () => import('../views/UploadView.vue')
const RelatoriosView = () => import('../views/RelatoriosView.vue')
const GraficosView = () => import('../views/GraficosView.vue')
import AppLayout from '../components/AppLayout.vue'
const RegisterView = () => import('../views/RegisterView.vue')
const AdminConsultoresView = () => import('../views/AdminConsultoresView.vue')
const CarteirasView = () => import('../views/CarteirasView.vue')
const PerfilView = () => import('../views/PerfilView.vue')
import { useAuthStore } from '../stores/authStore'

const routes = [

  {
    path: '/',
    name: 'home',
    component: HomeView
  },

  {
    path: '/login',
    name: 'login',
    component: LoginView
  },

  {
    path: '/cadastro',
    name: 'cadastro',
    component: RegisterView
  },

  {
    path: '/dashboard',
    component: AppLayout,
    meta: { requiresAuth: true },

    children: [
      { path: '/carteiras', name: 'carteiras', component: CarteirasView },
      { path: '/perfil', name: 'perfil', component: PerfilView },
      { path: '/consultores', name: 'consultores', component: AdminConsultoresView, meta: { requiresAdmin: true } },

      {
        path: '',
        name: 'dashboard',
        component: DashboardView
      },

      {
        path: '/upload',
        name: 'upload',
        component: UploadView
      },

      {
        path: '/relatorios',
        name: 'relatorios',
        component: RelatoriosView
      },

      {
        path: '/graficos',
        name: 'graficos',
        component: GraficosView
      }

    ]

  }

]

const router = createRouter({

  history: createWebHistory(),

  routes

})

router.beforeEach(async (to) => {
  document.documentElement.classList.add('route-loading')
  const auth = useAuthStore()
  if (to.matched.some((route) => route.meta.requiresAuth) && !auth.estaLogado) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.matched.some((route) => route.meta.requiresAuth)) {
    try {
      if (!auth.perfilVerificadoEm || Date.now() - auth.perfilVerificadoEm > 60000) await auth.carregarPerfil()
    } catch {
      auth.logout()
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }
  if ((to.name === 'login' || to.name === 'cadastro') && auth.estaLogado) {
    return { name: 'dashboard' }
  }
  if (auth.ehAdmin && (to.name === 'upload' || to.name === 'relatorios')) return { name: 'dashboard' }
  if (to.meta.requiresAdmin && !auth.ehAdmin) return { name: 'dashboard' }
})
router.afterEach(() => document.documentElement.classList.remove('route-loading'))
router.onError(() => document.documentElement.classList.remove('route-loading'))

export default router
