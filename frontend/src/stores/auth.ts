import { defineStore } from 'pinia'
import { ref } from 'vue'
import { authApi, type UserProfile } from '@/api'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem('nexops_token') || '')
  const user = ref<UserProfile | null>(null)

  async function login(username: string, password: string) {
    const res = await authApi.login({ username, password })
    token.value = res.token
    user.value = res.user
    localStorage.setItem('nexops_token', res.token)
  }

  async function fetchMe() {
    if (!token.value) return null
    const profile = await authApi.me()
    user.value = profile
    return profile
  }

  function hasPerm(permCode?: string): boolean {
    if (!permCode) return true
    if (!user.value) return false
    return user.value.permissions.includes(permCode)
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('nexops_token')
  }

  return { token, user, login, fetchMe, hasPerm, logout }
})
