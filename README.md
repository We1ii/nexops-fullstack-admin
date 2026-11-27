# NexOps — 企业级 IT 资产与工单运维管理平台（Java 全栈项目）

NexOps 是一套面向中大型企业内部 IT 运维场景的**全栈后台管理系统**，完整覆盖 **RBAC 精细化权限控制、IT 资产全生命周期管理、工单状态机流转、AOP 操作审计日志、ECharts 数据驾驶舱** 等核心企业级能力，适合作为 Java 全栈求职的核心作品与面试讲解项目。

---

## 1. 技术栈架构

| 层级 | 技术选型 | 说明 |
| --- | --- | --- |
| **后端框架** | Spring Boot 2.7.18 + JDK 8 | 经典企业级稳定版本，开箱即用 |
| **安全与鉴权** | Spring Security + JJWT (HS256) | 无状态 JWT 认证 + `@PreAuthorize` 方法级 RBAC 权限拦截 |
| **持久层** | MyBatis-Plus 3.5.5 | 分页插件、逻辑删除、Lambda 条件构造器 |
| **数据库** | H2（默认开发模式，零配置启动） / MySQL 8.0（生产模式） | 一套 DDL/DML 兼容双引擎，支持 `spring.profiles.active=mysql` 一键切换 |
| **审计与文档** | Spring AOP + SpringDoc OpenAPI 3 (Swagger UI) | `@AuditLog` 注解自动落库（参数脱敏+耗时统计） |
| **前端框架** | Vue 3 + TypeScript + Vite 6 | Composition API + 强类型工程化 |
| **UI 与可视化** | Element Plus + Pinia + Vue Router 4 + ECharts 5 | 动态侧边栏、自定义 `v-perm` 按钮权限指令、多维统计图表 |
| **部署容器化** | Docker + Docker Compose + Nginx | 一键编排 MySQL + 后端 + 前端反向代理 |

---

## 2. 核心功能模块

1. **数据驾驶舱（Dashboard）**
   - 核心 KPI 指标卡片（纳管资产总数/总估值、待处理工单、紧急工单、解决率、活跃用户）
   - ECharts 可视化：近 7 日工单趋势折线图、工单状态环形分布图、IT 资产分类柱状图
   - 最新工单动态实时列表
2. **工单流转中心（Ticket Workflow）**
   - 严格的状态机校验：`OPEN（待接单）→ IN_PROGRESS（处理中）→ RESOLVED（待验收）→ CLOSED（已关闭）` 以及 `REJECTED（驳回/重开）`
   - 支持关联 IT 资产、指派/改派运维工程师、SLA 时限管理
   - 工单详情抽屉内置完整处理时间线与评论协作
3. **IT 资产全生命周期管理（Asset Management）**
   - 支持服务器、笔记本、网络设备、显示器、软件许可分类管理
   - 多条件分页筛选、增删改查、负责人与部门归属、**一键导出 UTF-8 CSV 资产台账**
4. **RBAC 权限中心（System RBAC）**
   - **用户管理**：账号增删改查、BCrypt 加密、启停状态、多角色分配
   - **角色权限**：可视化菜单/按钮权限树（`el-tree`），实时控制左侧菜单与页面按钮显示
   - **审计日志**：基于自定义 `@AuditLog` + Spring AOP 切面，自动记录操作人、模块、HTTP 方法、脱敏参数、IP、耗时与执行结果

---

## 3. 快速启动指南（零外部依赖，开箱即用）

### 方式一：本地开发运行（推荐）

#### 1）启动后端（默认使用嵌入式 H2，无需安装 MySQL）
```bash
cd backend
mvn spring-boot:run
```
- 后端服务地址：`http://localhost:8080`
- Swagger API 文档：`http://localhost:8080/swagger-ui.html`
- H2 数据库控制台：`http://localhost:8080/h2-console`

> 如需连接本地 MySQL 8.0，创建数据库 `nexops_db` 后执行：
> `mvn spring-boot:run -Dspring-boot.run.profiles=mysql`

#### 2）启动前端
```bash
cd frontend
pnpm install
pnpm dev
```
- 前端访问地址：`http://localhost:5173`（已配置 Vite `/api` 代理至 `8080`）

### 方式二：Docker Compose 一键部署（MySQL 8 + 后端 + Nginx 前端）
```bash
docker compose up -d --build
```
访问 `http://localhost` 即可使用。

---

## 4. 内置演示账号（密码均为 `admin123`）

| 用户名 | 角色 | 权限范围说明 |
| --- | --- | --- |
| `admin` | 超级管理员 (`ADMIN`) | 全部菜单、按钮与系统管理权限 |
| `ops` | 运维工程师 (`OPS_ENGINEER`) | 驾驶舱、工单全量处理、资产编辑（无删除权限）、审计日志 |
| `alice` | 普通员工 (`EMPLOYEE`) | 驾驶舱、查看与提交工单（无流转权限）、查看资产（无增删改权限） |

---

## 5. 面试亮点与可讲技术点（简历参考）

- **前后端双层 RBAC 鉴权**：后端基于 Spring Security + JWT + `@PreAuthorize("hasAuthority(...)")` 做接口防越权；前端基于后端返回的菜单树动态渲染侧边栏，并通过 Vue Router 导航守卫与自定义指令 `v-perm` 实现路由级和按钮级权限控制。
- **有限状态机保障工单一致性**：在 `OpsTicketController` 中通过 `ALLOWED_TRANSITIONS` 定义合法状态流转图，防止非法跳跃状态，并在 `@Transactional` 事务内原子性更新工单与写入处理时间线。
- **无侵入式 AOP 操作审计**：自定义 `@AuditLog` 注解与 `@Around` 切面，统一拦截关键写操作，自动对 `password` 等敏感字段做正则脱敏并统计接口耗时。
- **工程化规范**：统一响应体 `Result<T>`、分页封装 `PageResult<T>`、全局异常处理 `@RestControllerAdvice`、JSR-303 参数校验、MockMvc 端到端集成测试。
