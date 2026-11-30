# NexOps — 企业级 IT 资产与工单运维管理平台（Java 全栈项目 v1.4）

NexOps 是一套面向中大型企业内部 IT 运维（ITSM + CMDB）场景的**全栈后台管理系统**，完整覆盖 **RBAC 精细化权限、组织架构树、数据字典、IT 资产全生命周期（乐观锁 + EasyExcel 批量导入）、工单有限状态机（跨表自动出库 + 附件上传 + SLA 定时监控）、Redis 会话/踢人/限流、WebSocket 实时站内信、AOP 操作审计日志、运维知识库沉淀与 ECharts 数据驾驶舱**。

---

## 1. 技术栈架构

| 层级 | 技术选型 | 说明 |
| --- | --- | --- |
| **后端框架** | Spring Boot 2.7.18 + JDK 8 | 企业级稳定基座 |
| **安全与会话** | Spring Security + JJWT (HS256) + Redis | 无状态 JWT + Redis 会话/黑名单/强制踢人/防爆破锁定 |
| **持久层** | MyBatis-Plus 3.5.5 | 分页插件、`@Version` 乐观锁插件、逻辑删除 |
| **数据库与缓存** | MySQL 8.0 / H2（零配置测试模式） + Redis 7 | `CacheService` 支持 Redis 故障自动降级至本地 TTL 内存缓存 |
| **实时通信与定时** | Spring WebSocket + `@Scheduled` | 工单实时站内信推送 + SLA 超时每分钟巡检 |
| **批量导入与审计** | Alibaba EasyExcel 3.3.4 + Spring AOP + OpenAPI 3 | Excel 模板下载与逐行校验导入、`@AuditLog` 审计、`@RateLimit` 限流 |
| **前端工程** | Vue 3 + TypeScript + Vite 6 + Element Plus + Pinia + ECharts 5 | 动态侧边栏、路由守卫、`v-perm` 按钮指令、WebSocket 实时小铃铛 |
| **容器编排** | Docker + Docker Compose + Nginx | 一键编排 MySQL 8 + Redis 7 + 后端 + 前端 |

---

## 2. 核心功能模块（v1.0 → v1.4 完整闭环）

1. **数据驾驶舱（Dashboard）**：KPI 指标卡（资产总估值、待处理/紧急/SLA 超时工单、SLA 达标率、解决率）、ECharts 趋势/分布/分类图表。
2. **工单流转中心（Ticket Workflow）**：
   - 有限状态机严格校验（`OPEN → IN_PROGRESS → RESOLVED → CLOSED / REJECTED`）
   - 跨表 `@Transactional` 事务联动：资产申领工单解决时自动将闲置资产出库并记履历（`@Version` 乐观锁防并发超领）
   - 附件上传下载（10MB、白名单校验）、处理时间线评论、SLA 超时高亮、**一键沉淀到运维知识库**
3. **IT 资产管理（CMDB）**：
   - 全生命周期流转（入库 / 领用 / 归还 / 送修 / 修复 / 报废）+ 完整流转履历抽屉
   - **EasyExcel 模板下载与批量导入**（逐行校验并输出成功/失败行号明细）+ CSV 台账导出
4. **运维知识库（Knowledge Base）**：排障文档分类检索、阅读量统计、Markdown 编辑、支持从工单一键复盘沉淀。
5. **系统管理与安全中心（RBAC + Redis + AOP）**：
   - 用户管理（左侧部门组织树联动筛选）、角色权限（`el-tree` 权限树）、部门架构树、数据字典管理
   - **在线用户监控**：实时查看在线会话与存储引擎状态，支持管理员**一键强制踢人下线**
   - **操作审计日志**：AOP 环绕切面自动脱敏记录操作人、路径、参数、IP 与毫秒耗时
   - **个人中心**：修改资料、校验原密码改密、查看我名下的资产

---

## 3. 快速启动指南

### 1）启动 MySQL 8.0 + Redis 7（Docker 一键启动）
```powershell
docker compose up -d mysql redis
```

### 2）启动后端
```powershell
cd backend
# 连接 Docker MySQL + Redis：
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
# 或零外部依赖直接运行（嵌入式 H2 + 内存降级缓存）：
mvn spring-boot:run
```
- 接口地址：`http://localhost:8080`
- Swagger 文档：`http://localhost:8080/swagger-ui.html`

### 3）启动前端
```powershell
cd frontend
pnpm install
pnpm dev
```
- 访问地址：`http://localhost:5173`

---

## 4. 内置演示账号（密码均为 `admin123`）

| 用户名 | 角色 | 权限范围 |
| --- | --- | --- |
| `admin` | 超级管理员 (`ADMIN`) | 全部菜单、按钮、在线用户踢人、部门/字典与系统配置 |
| `ops` | 运维工程师 (`OPS_ENGINEER`) | 驾驶舱、工单全量流转、资产流转与导入（无删除）、知识库编辑、审计日志 |
| `alice` | 普通员工 (`EMPLOYEE`) | 驾驶舱、提交/查看工单、查看资产、阅读运维知识库、个人中心 |
