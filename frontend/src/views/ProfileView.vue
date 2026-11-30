<template>
  <div class="profile-grid">
    <!-- Left summary -->
    <div class="card-panel profile-summary">
      <el-avatar :size="72" class="avatar-lg">{{ authStore.user?.nickname?.slice(0, 1) }}</el-avatar>
      <h3>{{ authStore.user?.nickname }}</h3>
      <div class="username">@{{ authStore.user?.username }}</div>
      <div class="role-tags">
        <el-tag v-for="r in authStore.user?.roles" :key="r" type="primary" size="small">{{ r }}</el-tag>
      </div>
      <el-descriptions :column="1" border size="small" style="width: 100%; margin-top: 18px">
        <el-descriptions-item label="所属部门">{{ authStore.user?.department || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ authStore.user?.email || '-' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ authStore.user?.phone || '-' }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <!-- Right tabs -->
    <div class="card-panel">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="基本资料" name="info">
          <el-form :model="profileForm" label-width="90px" style="max-width: 460px; margin-top: 12px">
            <el-form-item label="姓名" required>
              <el-input v-model="profileForm.nickname" />
            </el-form-item>
            <el-form-item label="所属部门">
              <el-input v-model="profileForm.department" />
            </el-form-item>
            <el-form-item label="电子邮箱">
              <el-input v-model="profileForm.email" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="profileForm.phone" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存资料</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="修改密码" name="password">
          <el-form :model="pwdForm" label-width="90px" style="max-width: 460px; margin-top: 12px">
            <el-form-item label="原密码" required>
              <el-input v-model="pwdForm.oldPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="新密码" required>
              <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 6 位" />
            </el-form-item>
            <el-form-item label="确认新密码" required>
              <el-input v-model="pwdForm.confirmPassword" type="password" show-password />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingPwd" @click="savePassword">确认修改</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="我名下的资产" name="assets">
          <el-table :data="myAssets" size="small" stripe style="margin-top: 8px">
            <el-table-column prop="assetCode" label="资产编号" width="140" />
            <el-table-column prop="assetName" label="资产名称" min-width="160" />
            <el-table-column prop="brandModel" label="品牌型号" min-width="150" />
            <el-table-column prop="location" label="存放位置" width="140" />
            <el-table-column prop="status" label="状态" width="90">
              <template #default="{ row }">
                <el-tag size="small" type="success">{{ row.status }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { assetApi, authApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const activeTab = ref('info')
const savingProfile = ref(false)
const savingPwd = ref(false)
const myAssets = ref<any[]>([])

const profileForm = reactive({
  nickname: authStore.user?.nickname || '',
  department: authStore.user?.department || '',
  email: authStore.user?.email || '',
  phone: authStore.user?.phone || ''
})

const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

async function saveProfile() {
  if (!profileForm.nickname.trim()) {
    ElMessage.warning('姓名不能为空')
    return
  }
  savingProfile.value = true
  try {
    const updated = await authApi.updateProfile(profileForm)
    authStore.user = updated
    ElMessage.success('个人资料已更新')
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写原密码和新密码')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  savingPwd.value = true
  try {
    await authApi.changePassword({
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword
    })
    ElMessage.success('密码修改成功，请重新登录')
    authStore.logout()
    router.push('/login')
  } finally {
    savingPwd.value = false
  }
}

onMounted(async () => {
  const res = await assetApi.page({ current: 1, size: 50, scope: 'mine' })
  myAssets.value = res.records
})
</script>

<style scoped>
.profile-grid {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 16px;
}
.profile-summary {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}
.avatar-lg {
  background: linear-gradient(135deg, #3b82f6, #6366f1);
  color: #fff;
  font-size: 28px;
  font-weight: 700;
}
.profile-summary h3 {
  margin: 14px 0 4px;
}
.username {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 10px;
}
.role-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
@media (max-width: 900px) {
  .profile-grid {
    grid-template-columns: 1fr;
  }
}
</style>
