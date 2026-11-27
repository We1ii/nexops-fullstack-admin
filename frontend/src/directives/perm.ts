import type { Directive } from 'vue'
import { useAuthStore } from '@/stores/auth'

export const permDirective: Directive<HTMLElement, string> = {
  mounted(el, binding) {
    const authStore = useAuthStore()
    if (binding.value && !authStore.hasPerm(binding.value)) {
      el.parentNode?.removeChild(el)
    }
  }
}
