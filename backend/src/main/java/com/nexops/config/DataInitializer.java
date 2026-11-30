package com.nexops.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.entity.*;
import com.nexops.mapper.*;
import com.nexops.task.SlaMonitorTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysDeptMapper deptMapper;
    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;
    private final OpsAssetMapper assetMapper;
    private final OpsAssetLogMapper assetLogMapper;
    private final OpsTicketMapper ticketMapper;
    private final OpsTicketCommentMapper commentMapper;
    private final OpsKbArticleMapper kbArticleMapper;
    private final SysAuditLogMapper auditLogMapper;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final SlaMonitorTask slaMonitorTask;

    @Override
    public void run(String... args) {
        ensureV12Columns();
        seedDepts();
        seedDicts();
        seedUsers();
        seedAssets();
        seedAssetLogs();
        seedTickets();
        seedKbArticles();
        seedAuditLogs();
        slaMonitorTask.scanOverdueTickets();
        log.info("NexOps initial demo data check complete.");
    }

    private void seedKbArticles() {
        if (kbArticleMapper.selectCount(null) > 0) {
            return;
        }
        insertKb("核心交换机光模块丢包排查标准手册", "INCIDENT", "交换机,光模块,丢包,网络",
                "## 1. 现象特征\nPrometheus 持续上报端口 CRC 错包或丢包率 > 1%。\n\n" +
                        "## 2. 排查步骤\n1. 登录交换机执行 `show interfaces transceiver detail` 查看光衰指标（正常范围 -3dBm ~ -12dBm）。\n" +
                        "2. 若 RX Power 低于 -15dBm，优先清洁光纤跳线端面并更换备用 SFP+ 光模块。\n" +
                        "3. 更换后持续观察 15 分钟确认丢包归零并更新资产维修履历。",
                2L, "林致远");

        insertKb("生产 MySQL 只读账号权限开通规范", "ACCESS", "MySQL,权限,安全规范",
                "## 1. 审批要求\n申请生产从库只读权限必须提供部门负责人邮件审批，单次有效期不超过 30 天。\n\n" +
                        "## 2. 执行步骤\n1. 仅在只读从库创建账号，禁止开放写权限与敏感隐私字段。\n" +
                        "2. 绑定跳板机源 IP 白名单并设置密码复杂度策略。\n" +
                        "3. 到期前 3 天由运维定时任务回收账号。",
                1L, "陈明远");

        insertKb("企业办公区 Wi-Fi 认证超时排查指南", "INCIDENT", "Wi-Fi,DHCP,AC控制器",
                "## 1. 常见原因\n会议室高峰期终端接入密集导致 DHCP 地址池耗尽或 Portal 认证响应延迟。\n\n" +
                        "## 2. 处理方案\n1. 检查 AC 控制器在线终端数与 DHCP 地址池利用率。\n" +
                        "2. 将办公网段 DHCP 租期从 24 小时调整为 4 小时，释放僵尸终端占用的 IP。",
                2L, "林致远");
    }

    private void insertKb(String title, String category, String tags, String content, Long authorId, String authorName) {
        OpsKbArticle a = new OpsKbArticle();
        a.setTitle(title);
        a.setCategory(category);
        a.setTags(tags);
        a.setContent(content);
        a.setAuthorId(authorId);
        a.setAuthorName(authorName);
        a.setViewCount(12);
        a.setCreateTime(LocalDateTime.now().minusDays(4));
        a.setUpdateTime(LocalDateTime.now().minusDays(1));
        kbArticleMapper.insert(a);
    }

    private void ensureV12Columns() {
        try {
            jdbcTemplate.execute("ALTER TABLE ops_asset ADD COLUMN version INT NOT NULL DEFAULT 0");
            log.info("Added ops_asset.version column for optimistic locking.");
        } catch (Exception ignored) {
        }
        try {
            jdbcTemplate.execute("ALTER TABLE ops_ticket ADD COLUMN overdue TINYINT NOT NULL DEFAULT 0");
            log.info("Added ops_ticket.overdue column for SLA monitoring.");
        } catch (Exception ignored) {
        }
        try {
            jdbcTemplate.execute("ALTER TABLE sys_role ADD COLUMN data_scope VARCHAR(20) NOT NULL DEFAULT 'ALL'");
            log.info("Added sys_role.data_scope column for row-level data permissions.");
        } catch (Exception ignored) {
        }
        try {
            jdbcTemplate.execute("ALTER TABLE ops_ticket ADD COLUMN rating TINYINT");
            log.info("Added ops_ticket.rating column.");
        } catch (Exception ignored) {
        }
        try {
            jdbcTemplate.execute("ALTER TABLE ops_ticket ADD COLUMN feedback VARCHAR(500)");
            log.info("Added ops_ticket.feedback column.");
        } catch (Exception ignored) {
        }
        try {
            // Ensure EMPLOYEE role defaults to SELF data scope for realistic row-level isolation
            jdbcTemplate.execute("UPDATE sys_role SET data_scope = 'SELF' WHERE role_code = 'EMPLOYEE'");
        } catch (Exception ignored) {
        }
    }

    private void seedAssetLogs() {
        if (assetLogMapper.selectCount(null) > 0) {
            return;
        }
        List<OpsAsset> assets = assetMapper.selectList(null);
        for (OpsAsset a : assets) {
            OpsAssetLog log1 = new OpsAssetLog();
            log1.setAssetId(a.getId());
            log1.setAssetCode(a.getAssetCode());
            log1.setActionType("PURCHASE");
            log1.setToStatus("IDLE");
            log1.setOperatorName("陈明远");
            log1.setRemark("采购入库登记");
            log1.setCreateTime(LocalDateTime.now().minusDays(10));
            assetLogMapper.insert(log1);

            if ("IN_USE".equals(a.getStatus())) {
                OpsAssetLog log2 = new OpsAssetLog();
                log2.setAssetId(a.getId());
                log2.setAssetCode(a.getAssetCode());
                log2.setActionType("ASSIGN");
                log2.setFromStatus("IDLE");
                log2.setToStatus("IN_USE");
                log2.setToOwner(a.getOwnerName());
                log2.setOperatorName("林致远");
                log2.setRemark("分配领用出库");
                log2.setCreateTime(LocalDateTime.now().minusDays(5));
                assetLogMapper.insert(log2);
            }
        }
    }

    private void seedDepts() {
        if (deptMapper.selectCount(null) > 0) {
            return;
        }
        SysDept root = insertDept(0L, "NexOps 科技集团", "陈明远", "13800138000", 1);
        insertDept(root.getId(), "平台架构部", "陈明远", "13800138000", 1);
        insertDept(root.getId(), "基础运维部", "林致远", "13800138001", 2);
        SysDept rd = insertDept(root.getId(), "产品研发部", "苏婉清", "13800138002", 3);
        insertDept(rd.getId(), "Java 后端研发组", "周子昂", "13800138003", 1);
        insertDept(rd.getId(), "前端与体验组", "苏婉清", "13800138002", 2);
    }

    private SysDept insertDept(Long parentId, String name, String leader, String phone, int sort) {
        SysDept d = new SysDept();
        d.setParentId(parentId);
        d.setDeptName(name);
        d.setLeader(leader);
        d.setPhone(phone);
        d.setSortOrder(sort);
        d.setStatus(1);
        d.setCreateTime(LocalDateTime.now().minusDays(20));
        d.setUpdateTime(LocalDateTime.now().minusDays(20));
        deptMapper.insert(d);
        return d;
    }

    private void seedDicts() {
        if (dictTypeMapper.selectCount(null) > 0) {
            return;
        }
        insertDictType("asset_category", "IT 资产分类", "资产台账设备分类");
        insertDictData("asset_category", "服务器", "SERVER", "primary", 1);
        insertDictData("asset_category", "笔记本", "LAPTOP", "success", 2);
        insertDictData("asset_category", "网络设备", "NETWORK", "warning", 3);
        insertDictData("asset_category", "显示器", "MONITOR", "info", 4);
        insertDictData("asset_category", "软件许可", "LICENSE", "primary", 5);

        insertDictType("asset_status", "资产状态", "资产全生命周期状态");
        insertDictData("asset_status", "闲置", "IDLE", "info", 1);
        insertDictData("asset_status", "使用中", "IN_USE", "success", 2);
        insertDictData("asset_status", "维修中", "MAINTENANCE", "warning", 3);
        insertDictData("asset_status", "已报废", "SCRAPPED", "danger", 4);

        insertDictType("ticket_category", "工单类型", "运维工单分类");
        insertDictData("ticket_category", "故障报修", "INCIDENT", "danger", 1);
        insertDictData("ticket_category", "变更发布", "CHANGE", "primary", 2);
        insertDictData("ticket_category", "资产申领", "ASSET_REQUEST", "success", 3);
        insertDictData("ticket_category", "权限申请", "ACCESS", "warning", 4);

        insertDictType("ticket_priority", "工单优先级", "对应默认 SLA 时限");
        insertDictData("ticket_priority", "紧急", "URGENT", "danger", 1);
        insertDictData("ticket_priority", "高", "HIGH", "warning", 2);
        insertDictData("ticket_priority", "中", "MEDIUM", "primary", 3);
        insertDictData("ticket_priority", "低", "LOW", "info", 4);

        insertDictType("ticket_status", "工单状态", "工单状态机节点");
        insertDictData("ticket_status", "待接单", "OPEN", "warning", 1);
        insertDictData("ticket_status", "处理中", "IN_PROGRESS", "primary", 2);
        insertDictData("ticket_status", "待验收", "RESOLVED", "success", 3);
        insertDictData("ticket_status", "已关闭", "CLOSED", "info", 4);
        insertDictData("ticket_status", "已驳回", "REJECTED", "danger", 5);
    }

    private void insertDictType(String type, String name, String remark) {
        SysDictType t = new SysDictType();
        t.setDictType(type);
        t.setDictName(name);
        t.setStatus(1);
        t.setRemark(remark);
        t.setCreateTime(LocalDateTime.now().minusDays(20));
        dictTypeMapper.insert(t);
    }

    private void insertDictData(String type, String label, String value, String tagType, int sort) {
        SysDictData d = new SysDictData();
        d.setDictType(type);
        d.setDictLabel(label);
        d.setDictValue(value);
        d.setTagType(tagType);
        d.setSortOrder(sort);
        d.setStatus(1);
        d.setCreateTime(LocalDateTime.now().minusDays(20));
        dictDataMapper.insert(d);
    }

    private void seedUsers() {
        if (userMapper.selectCount(null) > 0) {
            return;
        }
        String encoded = passwordEncoder.encode("admin123");

        SysUser admin = createUser("admin", encoded, "陈明远", "admin@nexops.io", "13800138000", "平台架构部");
        SysUser ops = createUser("ops", encoded, "林致远", "ops@nexops.io", "13800138001", "基础运维部");
        SysUser emp = createUser("alice", encoded, "苏婉清", "alice@nexops.io", "13800138002", "产品研发部");

        userRoleMapper.insert(new SysUserRole(null, admin.getId(), 1L));
        userRoleMapper.insert(new SysUserRole(null, ops.getId(), 2L));
        userRoleMapper.insert(new SysUserRole(null, emp.getId(), 3L));
    }

    private SysUser createUser(String username, String encodedPwd, String nickname, String email, String phone, String dept) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPassword(encodedPwd);
        u.setNickname(nickname);
        u.setEmail(email);
        u.setPhone(phone);
        u.setDepartment(dept);
        u.setStatus(1);
        u.setCreateTime(LocalDateTime.now().minusDays(15));
        u.setUpdateTime(LocalDateTime.now().minusDays(15));
        userMapper.insert(u);
        return u;
    }

    private void seedAssets() {
        if (assetMapper.selectCount(null) > 0) {
            return;
        }
        SysUser ops = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "ops"));
        SysUser emp = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "alice"));

        insertAsset("SRV-2026-001", "核心应用集群节点-01", "SERVER", "Dell PowerEdge R750", "SN-DL-88421", "北京亦庄机房 A03", "IN_USE", ops, "基础运维部", "2025-06-12", "42800.00", "承载核心微服务集群");
        insertAsset("SRV-2026-002", "MySQL 主从数据库节点", "SERVER", "Huawei FusionServer 2288H", "SN-HW-99210", "北京亦庄机房 A04", "IN_USE", ops, "基础运维部", "2025-07-08", "56000.00", "生产主库 128G 内存");
        insertAsset("LAP-2026-015", "开发工作站 MacBook Pro 16", "LAPTOP", "Apple M3 Pro 36G/1T", "SN-AP-33109", "总部 12F 研发区", "IN_USE", emp, "产品研发部", "2026-01-18", "21999.00", "前端/全栈开发主力机");
        insertAsset("LAP-2026-016", "备用运维笔记本 ThinkPad X1", "LAPTOP", "Lenovo ThinkPad X1 Carbon", "SN-LN-55213", "总部 10F IT 资产库", "IDLE", null, "基础运维部", "2026-02-04", "13499.00", "新员工入职备用机");
        insertAsset("NET-2026-008", "核心万兆交换机", "NETWORK", "Cisco Catalyst 9300", "SN-CS-71204", "北京亦庄机房 B01", "MAINTENANCE", ops, "基础运维部", "2024-11-20", "31500.00", "光模块告警，检修更换中");
        insertAsset("MON-2026-021", "4K 设计显示器", "MONITOR", "Dell UltraSharp U2723QE", "SN-DL-40128", "总部 12F 研发区", "IN_USE", emp, "产品研发部", "2026-01-20", "4599.00", "双屏办公配置");
        insertAsset("LIC-2026-003", "JetBrains All Products Pack", "LICENSE", "Enterprise 50 Seats", "LIC-JB-2026", "云端授权中心", "IN_USE", ops, "产品研发部", "2026-01-01", "85000.00", "年度研发工具链许可");
        insertAsset("SRV-2024-099", "旧版测试环境宿主机", "SERVER", "HP ProLiant DL380 Gen9", "SN-HP-10293", "总部仓库", "SCRAPPED", null, "基础运维部", "2021-03-15", "28000.00", "已过保，待集中报废处置");
    }

    private void insertAsset(String code, String name, String category, String brand, String sn,
                             String location, String status, SysUser owner, String dept,
                             String purchaseDate, String price, String remark) {
        OpsAsset a = new OpsAsset();
        a.setAssetCode(code);
        a.setAssetName(name);
        a.setCategory(category);
        a.setBrandModel(brand);
        a.setSerialNumber(sn);
        a.setLocation(location);
        a.setStatus(status);
        if (owner != null) {
            a.setOwnerId(owner.getId());
            a.setOwnerName(owner.getNickname());
        }
        a.setDepartment(dept);
        a.setPurchaseDate(LocalDate.parse(purchaseDate));
        a.setPurchasePrice(new BigDecimal(price));
        a.setRemark(remark);
        a.setCreateTime(LocalDateTime.now().minusDays(10));
        a.setUpdateTime(LocalDateTime.now().minusDays(2));
        assetMapper.insert(a);
    }

    private void seedTickets() {
        if (ticketMapper.selectCount(null) > 0) {
            return;
        }
        SysUser ops = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "ops"));
        SysUser emp = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "alice"));
        SysUser admin = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "admin"));
        OpsAsset netAsset = assetMapper.selectOne(new LambdaQueryWrapper<OpsAsset>().eq(OpsAsset::getAssetCode, "NET-2026-008"));
        OpsAsset dbAsset = assetMapper.selectOne(new LambdaQueryWrapper<OpsAsset>().eq(OpsAsset::getAssetCode, "SRV-2026-002"));

        OpsTicket t1 = insertTicket("TK-202611-001", "核心交换机端口丢包告警排查",
                "监控系统检测到北京亦庄机房 B01 交换机 Gi1/0/12 端口出现间歇性丢包，需尽快排查光模块状态。",
                "INCIDENT", "URGENT", "IN_PROGRESS", netAsset, emp, ops, 4, 0, null);
        insertComment(t1.getId(), emp, "COMMENT", "Prometheus 告警连续触发 3 次，麻烦优先排查。");
        insertComment(t1.getId(), ops, "STATUS_CHANGE", "已接单处理，正在机房检测光衰指标并准备备用 SFP+ 模块。");

        OpsTicket t2 = insertTicket("TK-202611-002", "申请开通生产只读数据库查询权限",
                "因季度报表对账需要，申请为产品研发部苏婉清开通 MySQL 从库只读权限（有效期 30 天）。",
                "ACCESS", "MEDIUM", "OPEN", dbAsset, emp, null, 24, 1, null);
        insertComment(t2.getId(), emp, "COMMENT", "已获部门负责人邮件审批，请协助配置白名单账号。");

        OpsTicket t3 = insertTicket("TK-202611-003", "新入职后端开发申领 MacBook 与显示器",
                "下周一新入职 1 名 Java 开发工程师，需提前准备笔记本电脑、4K 显示器及 VPN 账号。",
                "ASSET_REQUEST", "HIGH", "RESOLVED", null, admin, ops, 12, 2, "已从资产库出库 ThinkPad 备机并完成开发环境初始化。");
        insertComment(t3.getId(), ops, "STATUS_CHANGE", "设备已准备就绪，待行政签收确认后闭环。");

        insertTicket("TK-202611-004", "Nginx 网关 HTTPS 证书自动续期变更",
                "生产域名 *.nexops.io 的 SSL 证书将于 14 天后到期，计划在低峰期切换新证书并配置 certbot 自动续期。",
                "CHANGE", "HIGH", "CLOSED", null, ops, ops, 24, 3, "已完成证书替换并验证灰度流量正常。");

        insertTicket("TK-202611-005", "办公区 Wi-Fi 偶发认证超时",
                "12F 东侧会议室 Wi-Fi 连接时偶发 Portal 认证页加载缓慢。",
                "INCIDENT", "LOW", "CLOSED", null, emp, ops, 48, 4, "重启 AC 控制器并优化 DHCP 租期后恢复正常。");

        insertTicket("TK-202611-006", "申请扩容测试环境 Redis 内存至 16G",
                "压测场景下测试集群 Redis 频繁触发淘汰策略，影响接口性能测试。",
                "CHANGE", "MEDIUM", "OPEN", null, emp, ops, 24, 5, null);
    }

    private OpsTicket insertTicket(String no, String title, String desc, String category, String priority,
                                   String status, OpsAsset asset, SysUser requester, SysUser assignee,
                                   int slaHours, int daysAgo, String resolution) {
        OpsTicket t = new OpsTicket();
        t.setTicketNo(no);
        t.setTitle(title);
        t.setDescription(desc);
        t.setCategory(category);
        t.setPriority(priority);
        t.setStatus(status);
        if (asset != null) {
            t.setAssetId(asset.getId());
            t.setAssetCode(asset.getAssetCode());
        }
        t.setRequesterId(requester.getId());
        t.setRequesterName(requester.getNickname());
        if (assignee != null) {
            t.setAssigneeId(assignee.getId());
            t.setAssigneeName(assignee.getNickname());
        }
        t.setSlaHours(slaHours);
        t.setResolution(resolution);
        LocalDateTime created = LocalDateTime.now().minusDays(daysAgo).minusHours(2);
        t.setCreateTime(created);
        t.setUpdateTime(LocalDateTime.now().minusHours(1));
        if ("RESOLVED".equals(status) || "CLOSED".equals(status)) {
            t.setResolvedTime(created.plusHours(5));
        }
        if ("CLOSED".equals(status)) {
            t.setClosedTime(created.plusHours(8));
        }
        ticketMapper.insert(t);
        return t;
    }

    private void insertComment(Long ticketId, SysUser author, String actionType, String content) {
        OpsTicketComment c = new OpsTicketComment();
        c.setTicketId(ticketId);
        c.setAuthorId(author.getId());
        c.setAuthorName(author.getNickname());
        c.setActionType(actionType);
        c.setContent(content);
        c.setCreateTime(LocalDateTime.now().minusHours(1));
        commentMapper.insert(c);
    }

    private void seedAuditLogs() {
        if (auditLogMapper.selectCount(null) > 0) {
            return;
        }
        SysAuditLog log1 = new SysAuditLog();
        log1.setUsername("admin");
        log1.setModule("认证中心");
        log1.setAction("系统初始化完成");
        log1.setMethod("POST");
        log1.setRequestUri("/api/auth/login");
        log1.setRequestParams("{\"username\":\"admin\"}");
        log1.setIpAddress("127.0.0.1");
        log1.setStatus(1);
        log1.setCostMs(32L);
        log1.setCreateTime(LocalDateTime.now().minusHours(2));
        auditLogMapper.insert(log1);
    }
}
