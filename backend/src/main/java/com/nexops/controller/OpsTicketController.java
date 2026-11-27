package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.TicketCommentRequest;
import com.nexops.dto.TicketCreateRequest;
import com.nexops.dto.TicketTransitionRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsTicket;
import com.nexops.entity.OpsTicketComment;
import com.nexops.entity.SysUser;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.OpsTicketCommentMapper;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Tag(name = "工单流转中心")
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class OpsTicketController {

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = new HashMap<>();

    static {
        ALLOWED_TRANSITIONS.put("OPEN", new HashSet<>(Arrays.asList("IN_PROGRESS", "REJECTED")));
        ALLOWED_TRANSITIONS.put("IN_PROGRESS", new HashSet<>(Arrays.asList("RESOLVED", "OPEN", "REJECTED")));
        ALLOWED_TRANSITIONS.put("RESOLVED", new HashSet<>(Arrays.asList("CLOSED", "IN_PROGRESS")));
        ALLOWED_TRANSITIONS.put("REJECTED", new HashSet<>(Collections.singletonList("OPEN")));
        ALLOWED_TRANSITIONS.put("CLOSED", Collections.emptySet());
    }

    private final OpsTicketMapper ticketMapper;
    private final OpsTicketCommentMapper commentMapper;
    private final OpsAssetMapper assetMapper;
    private final SysUserMapper userMapper;

    @Operation(summary = "分页查询工单列表")
    @PreAuthorize("hasAuthority('ticket:list')")
    @GetMapping
    public Result<PageResult<OpsTicket>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String category) {

        LambdaQueryWrapper<OpsTicket> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsTicket::getTicketNo, keyword)
                    .or().like(OpsTicket::getTitle, keyword)
                    .or().like(OpsTicket::getRequesterName, keyword)
                    .or().like(OpsTicket::getAssigneeName, keyword));
        }
        if (StringUtils.hasText(status)) {
            qw.eq(OpsTicket::getStatus, status);
        }
        if (StringUtils.hasText(priority)) {
            qw.eq(OpsTicket::getPriority, priority);
        }
        if (StringUtils.hasText(category)) {
            qw.eq(OpsTicket::getCategory, category);
        }
        qw.orderByDesc(OpsTicket::getId);

        Page<OpsTicket> page = ticketMapper.selectPage(new Page<>(current, size), qw);
        return Result.ok(PageResult.of(page));
    }

    @Operation(summary = "查看工单详情与处理时间线")
    @PreAuthorize("hasAuthority('ticket:list')")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        OpsTicket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        List<OpsTicketComment> comments = commentMapper.selectList(
                new LambdaQueryWrapper<OpsTicketComment>()
                        .eq(OpsTicketComment::getTicketId, id)
                        .orderByAsc(OpsTicketComment::getId));

        Map<String, Object> data = new HashMap<>();
        data.put("ticket", ticket);
        data.put("comments", comments);
        data.put("nextStatuses", ALLOWED_TRANSITIONS.getOrDefault(ticket.getStatus(), Collections.emptySet()));
        return Result.ok(data);
    }

    @Operation(summary = "创建工单")
    @PreAuthorize("hasAuthority('ticket:create')")
    @AuditLog(module = "工单中心", action = "创建工单")
    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<OpsTicket> create(@Valid @RequestBody TicketCreateRequest req) {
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
        return Result.ok(ticket);
    }

    @Operation(summary = "工单状态流转 / 派单处理")
    @PreAuthorize("hasAuthority('ticket:handle')")
    @AuditLog(module = "工单中心", action = "工单状态流转")
    @PostMapping("/{id}/transition")
    @Transactional(rollbackFor = Exception.class)
    public Result<OpsTicket> transition(@PathVariable Long id, @Valid @RequestBody TicketTransitionRequest req) {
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

        String note = "状态由 " + currentStatus + " 变更为 " + target;
        if (StringUtils.hasText(req.getComment())) {
            note += "；备注：" + req.getComment();
        } else if (StringUtils.hasText(req.getResolution())) {
            note += "；处理方案：" + req.getResolution();
        }
        addTimeline(id, operator, "STATUS_CHANGE", note);
        return Result.ok(ticket);
    }

    @Operation(summary = "添加工单评论")
    @PreAuthorize("hasAuthority('ticket:list')")
    @AuditLog(module = "工单中心", action = "工单评论")
    @PostMapping("/{id}/comments")
    public Result<OpsTicketComment> addComment(@PathVariable Long id, @Valid @RequestBody TicketCommentRequest req) {
        OpsTicket ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        LoginUser currentUser = SecurityUtils.getCurrentUser();
        OpsTicketComment c = addTimeline(id, currentUser, "COMMENT", req.getContent());
        return Result.ok(c);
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
