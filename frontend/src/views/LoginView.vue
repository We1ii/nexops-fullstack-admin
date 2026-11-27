<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-hero">
        <div class="hero-badge">Java Full-Stack Enterprise System</div>
        <h1>NexOps</h1>
        <p class="hero-desc">
          企业级 IT 资产全生命周期与多级工单流转运维平台
        </p>
        <ul class="hero-features">
          <li>RBAC 精细化权限控制（动态菜单 + 按钮指令 + 接口鉴权）</li>
          <li>工单状态机引擎 + 处理时间线 + SLA 指标监控</li>
          <li>Spring AOP 全链路操作审计日志 + ECharts 数据驾驶舱</li>
        </ul>
      </div>

      <div class="login-form-wrap">
        <h2>账号登录</h2>
        <p class="sub-tip">选择下方演示角色一键填充，体验不同权限视角</p>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="handleLogin">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" size="large" prefix-icon="User" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入密码"
              size="large"
              prefix-icon="Lock"
            />
          </el-form-item>
          <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="handleLogin">
            登录系统
          </el-button>
        </el-form>

        <div class="demo-accounts">
          <div class="demo-title">快速切换演示账号（统一密码：admin123）</div>
          <div class="demo-btns">
            <el-button size="small" plain type="primary" @click="fillAccount('admin')">超级管理员 admin</el-button>
            <el-button size="small" plain type="success" @click="fillAccount('ops')">运维工程师 ops</el-button>
            <el-button size="small" plain type="info" @click="fillAccount('alice')">普通员工 alice</el-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: 'admin',
  password: 'admin123'
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function fillAccount(username: string) {
  form.username = username
  form.password = 'admin123'
}

async function handleLogin() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await authStore.login(form.username, form.password)
      ElMessage.success('登录成功，欢迎回来')
      router.push('/dashboard')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: radial-gradient(circle at top left, #1e293b, #0f172a 65%);
  padding: 24px;
}
.login-card {
  width: 900px;
  max-width: 100%;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  background: #ffffff;
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 25px 60px rgba(0, 0, 0, 0.35);
}
.login-hero {
  background: linear-gradient(155deg, #1d4ed8 0%, #312e81 100%);
  color: #f8fafc;
  padding: 44px 36px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.hero-badge {
  display: inline-block;
  align-self: flex-start;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  font-size: 12px;
  margin-bottom: 18px;
}
.login-hero h1 {
  font-size: 36px;
  margin: 0 0 12px;
  letter-spacing: 0.5px;
}
.hero-desc {
  font-size: 15px;
  color: #dbeafe;
  margin: 0 0 28px;
  line-height: 1.6;
}
.hero-features {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  font-size: 13px;
  color: #e0e7ff;
}
.hero-features li::before {
  content: '✓ ';
  color: #38bdf8;
  font-weight: 700;
}
.login-form-wrap {
  padding: 44px 38px;
}
.login-form-wrap h2 {
  margin: 0 0 6px;
  font-size: 24px;
  color: #0f172a;
}
.sub-tip {
  margin: 0 0 24px;
  font-size: 13px;
  color: #64748b;
}
.submit-btn {
  width: 100%;
  margin-top: 8px;
}
.demo-accounts {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px dashed #e2e8f0;
}
.demo-title {
  font-size: 12px;
  color: #64748b;
  margin-bottom: 10px;
}
.demo-btns {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
@media (max-width: 760px) {
  .login-card {
    grid-template-columns: 1fr;
  }
  .login-hero {
    display: none;
  }
}
</style>
