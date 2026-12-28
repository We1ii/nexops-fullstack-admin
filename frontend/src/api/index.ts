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
  phone?: string
  roles: string[]
  dataScope?: string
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
  logout: () => request.post('/auth/logout'),
  me: () => request.get<any, UserProfile>('/auth/me'),
  updateProfile: (data: { nickname: string; email?: string; phone?: string; department?: string }) =>
    request.put<any, UserProfile>('/auth/profile', data),
  changePassword: (data: { oldPassword: string; newPassword: string }) =>
    request.put('/auth/password', data)
}

export const onlineApi = {
  list: () => request.get<any, { storageMode: string; sessions: any[] }>('/system/online'),
  forceLogout: (jti: string) => request.delete(`/system/online/${jti}`)
}

export const noticeApi = {
  list: () => request.get<any, { records: any[]; unreadCount: number }>('/notices'),
  markRead: (id: number) => request.put(`/notices/${id}/read`),
  markAllRead: () => request.put('/notices/read-all')
}

export const deptApi = {
  tree: (keyword?: string) => request.get<any, any[]>('/system/depts/tree', { params: { keyword } }),
  create: (data: any) => request.post('/system/depts', data),
  update: (id: number, data: any) => request.put(`/system/depts/${id}`, data),
  delete: (id: number) => request.delete(`/system/depts/${id}`)
}

export const dictApi = {
  listTypes: (keyword?: string) => request.get<any, any[]>('/system/dicts/types', { params: { keyword } }),
  createType: (data: any) => request.post('/system/dicts/types', data),
  updateType: (id: number, data: any) => request.put(`/system/dicts/types/${id}`, data),
  deleteType: (id: number) => request.delete(`/system/dicts/types/${id}`),
  listData: (dictType: string, includeDisabled = false) =>
    request.get<any, any[]>(`/system/dicts/data/${dictType}`, { params: { includeDisabled } }),
  createData: (data: any) => request.post('/system/dicts/data', data),
  updateData: (id: number, data: any) => request.put(`/system/dicts/data/${id}`, data),
  deleteData: (id: number) => request.delete(`/system/dicts/data/${id}`)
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
  logs: (id: number) => request.get<any, any[]>(`/assets/${id}/logs`),
  action: (id: number, data: any) => request.post(`/assets/${id}/action`, data),
  downloadTemplate: () =>
    request.get<any, Blob>('/assets/import-template', { responseType: 'blob' }),
  importExcel: (file: File) => {
    const fd = new FormData()
    fd.append('file', file)
    return request.post<any, { total: number; successCount: number; failCount: number; errors: string[] }>(
      '/assets/import',
      fd,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    )
  },
  exportCsv: (params: Record<string, any>) =>
    request.get<any, Blob>('/assets/export', { params, responseType: 'blob' })
}

export const kbApi = {
  page: (params: Record<string, any>) => request.get<any, PageResult<any>>('/kb', { params }),
  detail: (id: number) => request.get<any, any>(`/kb/${id}`),
  create: (data: any) => request.post('/kb', data),
  update: (id: number, data: any) => request.put(`/kb/${id}`, data),
  delete: (id: number) => request.delete(`/kb/${id}`),
  fromTicket: (ticketId: number) => request.post<any, any>(`/kb/from-ticket/${ticketId}`),
  importFile: (file: File, title?: string, category?: string, tags?: string) => {
    const fd = new FormData()
    fd.append('file', file)
    if (title) fd.append('title', title)
    if (category) fd.append('category', category)
    if (tags) fd.append('tags', tags)
    return request.post<any, any>('/kb/import', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  importFiles: (files: File[], category?: string, tags?: string) => {
    const fd = new FormData()
    files.forEach((f) => fd.append('files', f))
    if (category) fd.append('category', category)
    if (tags) fd.append('tags', tags)
    return request.post<any, { total: number; successCount: number; failCount: number; articles: any[]; errors: string[] }>(
      '/kb/import-batch',
      fd,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    )
  }
}

export const ticketApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/tickets', { params }),
  detail: (id: number) => request.get<any, any>(`/tickets/${id}`),
  create: (data: any) => request.post('/tickets', data),
  transition: (id: number, data: any) => request.post(`/tickets/${id}/transition`, data),
  accept: (id: number, data: { approved: boolean; rating?: number; feedback?: string }) =>
    request.post(`/tickets/${id}/accept`, data),
  addComment: (id: number, content: string) =>
    request.post(`/tickets/${id}/comments`, { content }),
  uploadAttachment: (id: number, file: File) => {
    const fd = new FormData()
    fd.append('file', file)
    return request.post(`/tickets/${id}/attachments`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  downloadAttachment: (attachmentId: number) =>
    request.get<any, Blob>(`/tickets/attachments/${attachmentId}/download`, { responseType: 'blob' })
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

export const announcementApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/announcements', { params }),
  create: (data: any) => request.post('/announcements', data),
  update: (id: number, data: any) => request.put(`/announcements/${id}`, data),
  delete: (id: number) => request.delete(`/announcements/${id}`)
}

export const oncallApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/oncall', { params }),
  today: () => request.get<any, any>('/oncall/today'),
  create: (data: any) => request.post('/oncall', data),
  update: (id: number, data: any) => request.put(`/oncall/${id}`, data),
  delete: (id: number) => request.delete(`/oncall/${id}`)
}

export const inspectionApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/inspections', { params }),
  stats: () => request.get<any, { total: number; normalCount: number; abnormalCount: number }>('/inspections/stats'),
  submit: (data: any) => request.post<any, any>('/inspections', data)
}

export const certApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/certs', { params }),
  create: (data: any) => request.post('/certs', data),
  update: (id: number, data: any) => request.put(`/certs/${id}`, data),
  renew: (id: number, extendDays = 365) =>
    request.post(`/certs/${id}/renew`, null, { params: { extendDays } }),
  delete: (id: number) => request.delete(`/certs/${id}`)
}

export const releaseApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/releases', { params }),
  create: (data: any) => request.post('/releases', data),
  approve: (id: number, approved: boolean, comment: string) =>
    request.post(`/releases/${id}/approve`, null, { params: { approved, comment } }),
  deploy: (id: number, rollback = false) =>
    request.post(`/releases/${id}/deploy`, null, { params: { rollback } })
}

export const probeApi = {
  page: (params: Record<string, any>) =>
    request.get<any, PageResult<any>>('/probes', { params }),
  create: (data: any) => request.post('/probes', data),
  update: (id: number, data: any) => request.put(`/probes/${id}`, data),
  remove: (id: number) => request.delete(`/probes/${id}`),
  checkOne: (id: number) => request.post<any, any>(`/probes/${id}/check`),
  checkAll: () => request.post<any, any>('/probes/check-all')
}

export const monitorApi = {
  metrics: () => request.get<any, any>('/system/monitor/metrics')
}

export const aiApi = {
  status: () => request.get<any, any>('/ai/status')
}