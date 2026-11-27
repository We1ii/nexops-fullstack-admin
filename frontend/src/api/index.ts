import request from './request'

export interface MenuItem {
  id: number
  parentId: number
  menuName: string
  menuType: string
  path?: string
  component?: string
  permCode?: string
  icon?: string
  children?: MenuItem[]
}

export interface UserProfile {
  id: number
  username: string
  nickname: string
  department?: string
  email?: string
  roles: string[]
  permissions: string[]
  menus: MenuItem[]
}

export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}

export const authApi = {
  login: (data: { username: string; password: string }) =>
    request.post<any, { token: string; user: UserProfile }>('/auth/login', data),
  me: () => request.get<any, UserProfile>('/auth/me')
}

export const dashboardApi = {
  overview: () => request.get<any, any>('/dashboard/overview')
}

export const assetApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/assets', { params }),
  options: () => request.get<any, any[]>('/assets/options'),
  create: (data: any) => request.post('/assets', data),
  update: (id: number, data: any) => request.put(`/assets/${id}`, data),
  delete: (id: number) => request.delete(`/assets/${id}`),
  exportCsv: (params: Record<string, any>) =>
    request.get<any, Blob>('/assets/export', { params, responseType: 'blob' })
}

export const ticketApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/tickets', { params }),
  detail: (id: number) => request.get<any, any>(`/tickets/${id}`),
  create: (data: any) => request.post('/tickets', data),
  transition: (id: number, data: any) => request.post(`/tickets/${id}/transition`, data),
  addComment: (id: number, content: string) =>
    request.post(`/tickets/${id}/comments`, { content })
}

export const userApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/system/users', { params }),
  options: () => request.get<any, any[]>('/system/users/options'),
  create: (data: any) => request.post('/system/users', data),
  update: (id: number, data: any) => request.put(`/system/users/${id}`, data),
  delete: (id: number) => request.delete(`/system/users/${id}`)
}

export const roleApi = {
  list: () => request.get<any, any[]>('/system/roles'),
  menuTree: () => request.get<any, MenuItem[]>('/system/roles/menus'),
  create: (data: any) => request.post('/system/roles', data),
  update: (id: number, data: any) => request.put(`/system/roles/${id}`, data),
  delete: (id: number) => request.delete(`/system/roles/${id}`)
}

export const auditApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/system/audit-logs', { params })
}
