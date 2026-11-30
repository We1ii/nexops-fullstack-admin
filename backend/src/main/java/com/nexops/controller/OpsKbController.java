package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsKbArticle;
import com.nexops.entity.OpsTicket;
import com.nexops.entity.OpsTicketComment;
import com.nexops.mapper.OpsKbArticleMapper;
import com.nexops.mapper.OpsTicketCommentMapper;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "运维知识库")
@RestController
@RequestMapping("/api/kb")
@RequiredArgsConstructor
public class OpsKbController {

    private final OpsKbArticleMapper kbMapper;
    private final OpsTicketMapper ticketMapper;
    private final OpsTicketCommentMapper commentMapper;

    @Operation(summary = "分页检索知识库文档")
    @PreAuthorize("hasAuthority('kb:list')")
    @GetMapping
    public Result<PageResult<OpsKbArticle>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {

        LambdaQueryWrapper<OpsKbArticle> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsKbArticle::getTitle, keyword)
                    .or().like(OpsKbArticle::getTags, keyword)
                    .or().like(OpsKbArticle::getContent, keyword));
        }
        if (StringUtils.hasText(category)) {
            qw.eq(OpsKbArticle::getCategory, category);
        }
        qw.orderByDesc(OpsKbArticle::getId);
        Page<OpsKbArticle> page = kbMapper.selectPage(new Page<>(current, size), qw);
        return Result.ok(PageResult.of(page));
    }

    @Operation(summary = "查看文档详情（自动累加阅读量）")
    @PreAuthorize("hasAuthority('kb:list')")
    @GetMapping("/{id}")
    public Result<OpsKbArticle> detail(@PathVariable Long id) {
        OpsKbArticle article = kbMapper.selectById(id);
        if (article == null) {
            throw new BusinessException("知识库文档不存在");
        }
        article.setViewCount((article.getViewCount() == null ? 0 : article.getViewCount()) + 1);
        kbMapper.updateById(article);
        return Result.ok(article);
    }

    @Operation(summary = "新建知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "新建文档")
    @PostMapping
    public Result<OpsKbArticle> create(@RequestBody OpsKbArticle req) {
        if (!StringUtils.hasText(req.getTitle()) || !StringUtils.hasText(req.getContent())) {
            throw new BusinessException("标题和正文内容不能为空");
        }
        LoginUser user = SecurityUtils.getCurrentUser();
        req.setId(null);
        req.setAuthorId(user.getUserId());
        req.setAuthorName(user.getUser().getNickname());
        if (!StringUtils.hasText(req.getCategory())) req.setCategory("INCIDENT");
        req.setViewCount(0);
        req.setCreateTime(LocalDateTime.now());
        req.setUpdateTime(LocalDateTime.now());
        kbMapper.insert(req);
        return Result.ok(req);
    }

    @Operation(summary = "更新知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "更新文档")
    @PutMapping("/{id}")
    public Result<OpsKbArticle> update(@PathVariable Long id, @RequestBody OpsKbArticle req) {
        OpsKbArticle existing = kbMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException("知识库文档不存在");
        }
        existing.setTitle(req.getTitle());
        existing.setCategory(req.getCategory());
        existing.setTags(req.getTags());
        existing.setContent(req.getContent());
        existing.setUpdateTime(LocalDateTime.now());
        kbMapper.updateById(existing);
        return Result.ok(existing);
    }

    @Operation(summary = "删除知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "删除文档")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        kbMapper.deleteById(id);
        return Result.ok();
    }

    @Operation(summary = "从已解决/已关闭工单一键沉淀为知识库文档")
    @PreAuthorize("hasAuthority('kb:edit')")
    @AuditLog(module = "运维知识库", action = "工单沉淀为知识库")
    @PostMapping("/from-ticket/{ticketId}")
    public Result<OpsKbArticle> createFromTicket(@PathVariable Long ticketId) {
        OpsTicket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        OpsKbArticle existed = kbMapper.selectOne(new LambdaQueryWrapper<OpsKbArticle>()
                .eq(OpsKbArticle::getSourceTicketId, ticketId));
        if (existed != null) {
            return Result.ok(existed);
        }

        List<OpsTicketComment> comments = commentMapper.selectList(
                new LambdaQueryWrapper<OpsTicketComment>()
                        .eq(OpsTicketComment::getTicketId, ticketId)
                        .orderByAsc(OpsTicketComment::getId));

        StringBuilder md = new StringBuilder();
        md.append("## 1. 问题背景（来源工单：").append(ticket.getTicketNo()).append("）\n\n");
        md.append(ticket.getDescription() != null ? ticket.getDescription() : "").append("\n\n");
        md.append("## 2. 最终处理方案\n\n");
        md.append(StringUtils.hasText(ticket.getResolution()) ? ticket.getResolution() : "详见下方排查记录").append("\n\n");
        if (!comments.isEmpty()) {
            md.append("## 3. 排查与流转记录\n\n");
            for (OpsTicketComment c : comments) {
                md.append("- **").append(c.getAuthorName()).append("**：").append(c.getContent()).append("\n");
            }
        }

        LoginUser user = SecurityUtils.getCurrentUser();
        OpsKbArticle article = new OpsKbArticle();
        article.setTitle("【复盘】" + ticket.getTitle());
        article.setCategory(ticket.getCategory());
        article.setTags(ticket.getAssetCode() != null ? ticket.getAssetCode() + ",工单沉淀" : "工单沉淀,排障手册");
        article.setContent(md.toString());
        article.setAuthorId(user.getUserId());
        article.setAuthorName(user.getUser().getNickname());
        article.setSourceTicketId(ticket.getId());
        article.setSourceTicketNo(ticket.getTicketNo());
        article.setViewCount(0);
        article.setCreateTime(LocalDateTime.now());
        article.setUpdateTime(LocalDateTime.now());
        kbMapper.insert(article);
        return Result.ok(article);
    }
}
