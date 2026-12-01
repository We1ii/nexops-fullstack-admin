package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.dto.TicketAcceptRequest;
import com.nexops.dto.TicketCommentRequest;
import com.nexops.dto.TicketCreateRequest;
import com.nexops.dto.TicketTransitionRequest;
import com.nexops.entity.*;
import com.nexops.mapper.*;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import com.nexops.service.NoticeService;
import com.nexops.service.OpsTicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OpsTicketServiceImpl implements OpsTicketService {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = new HashMap<>();
    private static final Set<String> ALLOWED_EXT = new HashSet<>(Arrays.asList(
            "png", "jpg", "jpeg", "gif", "webp", "pdf", "txt", "log", "zip", "xlsx", "docx", "csv"));
    private static final Path UPLOAD_DIR = Paths.get("uploads", "tickets").toAbsolutePath().normalize();

    static {
        ALLOWED_TRANSITIONS.put("OPEN", new HashSet<>(Arrays.asList("IN_PROGRESS", "REJECTED")));
        ALLOWED_TRANSITIONS.put("IN_PROGRESS", new HashSet<>(Arrays.asList("RESOLVED", "OPEN", "REJECTED")));
        ALLOWED_TRANSITIONS.put("RESOLVED", new HashSet<>(Arrays.asList("CLOSED", "IN_PROGRESS")));
        ALLOWED_TRANSITIONS.put("REJECTED", new HashSet<>(Collections.singletonList("OPEN")));
        ALLOWED_TRANSITIONS.put("CLOSED", Collections.emptySet());
    }

    private final OpsTicketMapper ticketMapper;
    private final OpsTicketCommentMapper commentMapper;
    private final OpsTicketAttachmentMapper attachmentMapper;
    private final OpsAssetMapper assetMapper;
    private final OpsAssetLogMapper assetLogMapper;
    private final SysUserMapper userMapper;
    private final NoticeService noticeService;

    @Override
    public PageResult<OpsTicket> page(long current, long size, String keyword, String status, String priority, String category, String scope) {
        LambdaQueryWrapper<OpsTicket> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsTicket::getTicketNo, keyword)
                    .or().like(OpsTicket::getTitle, keyword)
                    .or().like(OpsTicket::getRequesterName, keyword)
                    .or().like(OpsTicket::getAssigneeName, keyword));
        }
        if (StringUtils.hasText(status)) qw.eq(OpsTicket::getStatus, status);
        if (StringUtils.hasText(priority)) qw.eq(OpsTicket::getPriority, priority);
        if (StringUtils.hasText(category)) qw.eq(OpsTicket::getCategory, category);

        LoginUser currentUser = SecurityUtils.getCurrentUser();
        if ("SELF".equals(currentUser.getDataScope())) {
            qw.and(w -> w.eq(OpsTicket::getRequesterId, currentUser.getUserId())
                    .or().eq(OpsTicket::getAssigneeId, currentUser.getUserId()));
        } else if ("DEPT".equals(currentUser.getDataScope()) && StringUtils.hasText(currentUser.getUser().getDepartment())) {
            List<SysUser> deptUsers = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getDepartment, currentUser.getUser().getDepartment()));
            List<Long> deptUserIds = new ArrayList<>();
            for (SysUser u : deptUsers) deptUserIds.add(u.getId());
            if (!deptUserIds.isEmpty()) {
                qw.and(w -> w.in(OpsTicket::getRequesterId, deptUserIds)
                        .or().in(OpsTicket::getAssigneeId, deptUserIds));
            } else {
                qw.eq(OpsTicket::getRequesterId, currentUser.getUserId());
            }
        }

        if ("mine".equals(scope)) {
            qw.eq(OpsTicket::getRequesterId, currentUser.getUserId());
        } else if ("assigned".equals(scope)) {
            qw.eq(OpsTicket::getAssigneeId, currentUser.getUserId());
        }
        qw.orderByDesc(OpsTicket::getId);

        Page<OpsTicket> page = ticketMapper.selectPage(new Page<>(current, size), qw);
        return PageResult.of(page);
    }

    @Override
    public Map<String, Object> detail(Long id) {
        OpsTicket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        List<OpsTicketComment> comments = commentMapper.selectList(
                new LambdaQueryWrapper<OpsTicketComment>()
                        .eq(OpsTicketComment::getTicketId, id)
                        .orderByAsc(OpsTicketComment::getId));
        List<OpsTicketAttachment> attachments = attachmentMapper.selectList(
                new LambdaQueryWrapper<OpsTicketAttachment>()
                        .eq(OpsTicketAttachment::getTicketId, id)
                        .orderByDesc(OpsTicketAttachment::getId));

        Map<String, Object> data = new HashMap<>();
        data.put("ticket", ticket);
        data.put("comments", comments);
        data.put("attachments", attachments);
        data.put("nextStatuses", ALLOWED_TRANSITIONS.getOrDefault(ticket.getStatus(), Collections.emptySet()));
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OpsTicket create(TicketCreateRequest req) {
        LoginUser currentUser = SecurityUtils.getCurrentUser();
        OpsTicket ticket = new OpsTicket();
        String prefix = "TK-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long seq = ticketMapper.selectCount(null) + 1;
        ticket.setTicketNo(String.format("%s-%03d", prefix, seq));
        ticket.setTitle(req.getTitle());
        ticket.setDescription(req.getDescription());
        ticket.setCategory(req.getCategory());
        ticket.setPriority(req.getPriority());
        ticket.setStatus("OPEN");
        ticket.setRequesterId(currentUser.getUserId());
        ticket.setRequesterName(currentUser.getUser().getNickname());
        ticket.setSlaHours(req.getSlaHours() != null ? req.getSlaHours() : defaultSlaByPriority(req.getPriority()));
        ticket.setOverdue(0);

        if (req.getAssetId() != null) {
            OpsAsset asset = assetMapper.selectById(req.getAssetId());
            if (asset != null) {
                ticket.setAssetId(asset.getId());
                ticket.setAssetCode(asset.getAssetCode());
            }
        }
        if (req.getAssigneeId() != null) {
            SysUser assignee = userMapper.selectById(req.getAssigneeId());
            if (assignee != null) {
                ticket.setAssigneeId(assignee.getId());
                ticket.setAssigneeName(assignee.getNickname());
            }
        }
        ticket.setCreateTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.insert(ticket);

        addTimeline(ticket.getId(), currentUser, "STATUS_CHANGE", "创建了工单，当前状态：待接单 (OPEN)");

        if (ticket.getAssigneeId() != null && !Objects.equals(ticket.getAssigneeId(), currentUser.getUserId())) {
            noticeService.sendNotice(ticket.getAssigneeId(),
                    "新工单指派：" + ticket.getTicketNo(),
                    currentUser.getUser().getNickname() + " 创建并指派了工单《" + ticket.getTitle() + "》",
                    "TICKET", ticket.getId());
        } else if ("URGENT".equals(ticket.getPriority())) {
            noticeService.sendNotice(1L,
                    "紧急工单告警：" + ticket.getTicketNo(),
                    currentUser.getUser().getNickname() + " 提交了紧急工单《" + ticket.getTitle() + "》",
                    "URGENT", ticket.getId());
        }
        return ticket;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OpsTicket transition(Long id, TicketTransitionRequest req) {
        OpsTicket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        String currentStatus = ticket.getStatus();
        String target = req.getTargetStatus();
        Set<String> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Collections.emptySet());
        if (!allowed.contains(target)) {
            throw new BusinessException("不允许从状态 " + currentStatus + " 流转至 " + target);
        }

        LoginUser operator = SecurityUtils.getCurrentUser();
        ticket.setStatus(target);

        if (req.getAssigneeId() != null) {
            SysUser assignee = userMapper.selectById(req.getAssigneeId());
            if (assignee != null) {
                ticket.setAssigneeId(assignee.getId());
                ticket.setAssigneeName(assignee.getNickname());
            }
        } else if ("IN_PROGRESS".equals(target) && ticket.getAssigneeId() == null) {
            ticket.setAssigneeId(operator.getUserId());
            ticket.setAssigneeName(operator.getUser().getNickname());
        }

        if (StringUtils.hasText(req.getResolution())) {
            ticket.setResolution(req.getResolution());
        }
        if ("RESOLVED".equals(target)) {
            ticket.setResolvedTime(LocalDateTime.now());
        } else if ("CLOSED".equals(target)) {
            ticket.setClosedTime(LocalDateTime.now());
        }
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.updateById(ticket);

        syncLinkedAsset(ticket, target, operator);

        String note = "状态由 " + currentStatus + " 变更为 " + target;
        if (StringUtils.hasText(req.getComment())) {
            note += "；备注：" + req.getComment();
        } else if (StringUtils.hasText(req.getResolution())) {
            note += "；处理方案：" + req.getResolution();
        }
        addTimeline(id, operator, "STATUS_CHANGE", note);

        if (ticket.getRequesterId() != null && !Objects.equals(ticket.getRequesterId(), operator.getUserId())) {
            noticeService.sendNotice(ticket.getRequesterId(),
                    "工单状态更新：" + ticket.getTicketNo(),
                    operator.getUser().getNickname() + " 将您的工单《" + ticket.getTitle() + "》变更为 " + target,
                    "TICKET", ticket.getId());
        }
        return ticket;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OpsTicket accept(Long id, TicketAcceptRequest req) {
        OpsTicket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        if (!"RESOLVED".equals(ticket.getStatus())) {
            throw new BusinessException("仅待验收 (RESOLVED) 状态的工单允许验收操作");
        }
        LoginUser currentUser = SecurityUtils.getCurrentUser();
        boolean isRequester = Objects.equals(ticket.getRequesterId(), currentUser.getUserId());
        boolean isAdmin = currentUser.getRoles().contains("ADMIN");
        if (!isRequester && !isAdmin) {
            throw new BusinessException(403, "仅工单申请人本人可执行验收评价");
        }

        if (Boolean.TRUE.equals(req.getApproved())) {
            int stars = req.getRating() != null ? req.getRating() : 5;
            ticket.setStatus("CLOSED");
            ticket.setClosedTime(LocalDateTime.now());
            ticket.setRating(stars);
            ticket.setFeedback(req.getFeedback());
            ticket.setUpdateTime(LocalDateTime.now());
            ticketMapper.updateById(ticket);

            String note = "申请人已确认验收并关闭工单，满意度：" + stars + " 星"
                    + (StringUtils.hasText(req.getFeedback()) ? "；评价：" + req.getFeedback() : "");
            addTimeline(id, currentUser, "STATUS_CHANGE", note);

            if (ticket.getAssigneeId() != null && !Objects.equals(ticket.getAssigneeId(), currentUser.getUserId())) {
                noticeService.sendNotice(ticket.getAssigneeId(),
                        "工单已验收好评：" + ticket.getTicketNo(),
                        currentUser.getUser().getNickname() + " 已验收关闭《" + ticket.getTitle() + "》，评分 " + stars + " 星",
                        "TICKET", ticket.getId());
            }
        } else {
            ticket.setStatus("IN_PROGRESS");
            ticket.setUpdateTime(LocalDateTime.now());
            ticketMapper.updateById(ticket);

            String reason = StringUtils.hasText(req.getFeedback()) ? req.getFeedback() : "问题尚未完全解决";
            addTimeline(id, currentUser, "STATUS_CHANGE", "申请人验收未通过，已打回重新处理；原因：" + reason);

            if (ticket.getAssigneeId() != null && !Objects.equals(ticket.getAssigneeId(), currentUser.getUserId())) {
                noticeService.sendNotice(ticket.getAssigneeId(),
                        "工单被打回重做：" + ticket.getTicketNo(),
                        currentUser.getUser().getNickname() + " 打回了《" + ticket.getTitle() + "》：" + reason,
                        "URGENT", ticket.getId());
            }
        }
        return ticket;
    }

    @Override
    public OpsTicketComment addComment(Long id, TicketCommentRequest req) {
        if (ticketMapper.selectById(id) == null) {
            throw new BusinessException("工单不存在");
        }
        return addTimeline(id, SecurityUtils.getCurrentUser(), "COMMENT", req.getContent());
    }

    @Override
    public OpsTicketAttachment uploadAttachment(Long id, MultipartFile file) {
        if (ticketMapper.selectById(id) == null) {
            throw new BusinessException("工单不存在");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        String original = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException("不支持的文件类型: ." + ext);
        }
        try {
            Files.createDirectories(UPLOAD_DIR);
            String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Path target = UPLOAD_DIR.resolve(storedName).normalize();
            file.transferTo(target.toFile());

            OpsTicketAttachment att = new OpsTicketAttachment();
            att.setTicketId(id);
            att.setFileName(original);
            att.setStoredName(storedName);
            att.setContentType(file.getContentType());
            att.setFileSize(file.getSize());
            att.setUploaderName(SecurityUtils.getCurrentUser().getUser().getNickname());
            att.setCreateTime(LocalDateTime.now());
            attachmentMapper.insert(att);
            return att;
        } catch (IOException e) {
            throw new BusinessException("文件保存失败: " + e.getMessage());
        }
    }

    @Override
    public AttachmentDownload loadAttachment(Long attachmentId) {
        OpsTicketAttachment att = attachmentMapper.selectById(attachmentId);
        if (att == null) {
            throw new BusinessException("附件不存在");
        }
        Path filePath = UPLOAD_DIR.resolve(att.getStoredName()).normalize();
        if (!Files.exists(filePath)) {
            throw new BusinessException("附件文件已丢失");
        }
        return new AttachmentDownload(att, new FileSystemResource(filePath));
    }

    private void syncLinkedAsset(OpsTicket ticket, String target, LoginUser operator) {
        if (ticket.getAssetId() == null) return;
        OpsAsset asset = assetMapper.selectById(ticket.getAssetId());
        if (asset == null || "SCRAPPED".equals(asset.getStatus())) return;

        if ("ASSET_REQUEST".equals(ticket.getCategory())
                && ("RESOLVED".equals(target) || "CLOSED".equals(target))
                && "IDLE".equals(asset.getStatus())) {
            String fromStatus = asset.getStatus();
            String fromOwner = asset.getOwnerName();
            SysUser requester = userMapper.selectById(ticket.getRequesterId());
            asset.setStatus("IN_USE");
            asset.setOwnerId(ticket.getRequesterId());
            asset.setOwnerName(ticket.getRequesterName());
            if (requester != null && StringUtils.hasText(requester.getDepartment())) {
                asset.setDepartment(requester.getDepartment());
            }
            asset.setUpdateTime(LocalDateTime.now());
            if (assetMapper.updateById(asset) == 0) {
                throw new BusinessException("关联资产已被并发领用，工单流转已回滚，请刷新后重试");
            }
            insertAssetLog(asset, "TICKET_ASSIGN", fromStatus, "IN_USE", fromOwner, ticket.getRequesterName(),
                    operator.getUser().getNickname(), ticket.getTicketNo(), "由资产申领工单自动触发出库");
            addTimeline(ticket.getId(), operator, "STATUS_CHANGE",
                    "已自动将关联资产 " + asset.getAssetCode() + " 出库并分配给 " + ticket.getRequesterName());
        } else if ("INCIDENT".equals(ticket.getCategory())) {
            if ("IN_PROGRESS".equals(target) && !"MAINTENANCE".equals(asset.getStatus())) {
                String fromStatus = asset.getStatus();
                asset.setStatus("MAINTENANCE");
                asset.setUpdateTime(LocalDateTime.now());
                if (assetMapper.updateById(asset) == 0) {
                    throw new BusinessException("关联资产并发状态冲突，请刷新重试");
                }
                insertAssetLog(asset, "REPAIR", fromStatus, "MAINTENANCE", asset.getOwnerName(), asset.getOwnerName(),
                        operator.getUser().getNickname(), ticket.getTicketNo(), "故障工单接单处理，资产自动进入维修状态");
                addTimeline(ticket.getId(), operator, "STATUS_CHANGE",
                        "关联资产 " + asset.getAssetCode() + " 已自动标记为维修中 (MAINTENANCE)");
            } else if (("RESOLVED".equals(target) || "CLOSED".equals(target)) && "MAINTENANCE".equals(asset.getStatus())) {
                String restoredStatus = asset.getOwnerId() != null ? "IN_USE" : "IDLE";
                asset.setStatus(restoredStatus);
                asset.setUpdateTime(LocalDateTime.now());
                if (assetMapper.updateById(asset) == 0) {
                    throw new BusinessException("关联资产并发状态冲突，请刷新重试");
                }
                insertAssetLog(asset, "FINISH_REPAIR", "MAINTENANCE", restoredStatus, asset.getOwnerName(), asset.getOwnerName(),
                        operator.getUser().getNickname(), ticket.getTicketNo(), "故障工单已解决，资产自动恢复正常状态");
                addTimeline(ticket.getId(), operator, "STATUS_CHANGE",
                        "关联资产 " + asset.getAssetCode() + " 已自动恢复为 " + restoredStatus);
            }
        }
    }

    private void insertAssetLog(OpsAsset asset, String actionType, String fromStatus, String toStatus,
                                String fromOwner, String toOwner, String operatorName, String ticketNo, String remark) {
        OpsAssetLog log = new OpsAssetLog();
        log.setAssetId(asset.getId());
        log.setAssetCode(asset.getAssetCode());
        log.setActionType(actionType);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setFromOwner(fromOwner);
        log.setToOwner(toOwner);
        log.setOperatorName(operatorName);
        log.setTicketNo(ticketNo);
        log.setRemark(remark);
        log.setCreateTime(LocalDateTime.now());
        assetLogMapper.insert(log);
    }

    private OpsTicketComment addTimeline(Long ticketId, LoginUser user, String actionType, String content) {
        OpsTicketComment c = new OpsTicketComment();
        c.setTicketId(ticketId);
        c.setAuthorId(user.getUserId());
        c.setAuthorName(user.getUser().getNickname());
        c.setActionType(actionType);
        c.setContent(content);
        c.setCreateTime(LocalDateTime.now());
        commentMapper.insert(c);
        return c;
    }

    private int defaultSlaByPriority(String priority) {
        switch (priority) {
            case "URGENT": return 4;
            case "HIGH": return 12;
            case "LOW": return 48;
            default: return 24;
        }
    }
}
