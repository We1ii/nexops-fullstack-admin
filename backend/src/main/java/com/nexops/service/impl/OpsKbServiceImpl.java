package com.nexops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.entity.OpsKbArticle;
import com.nexops.entity.OpsTicket;
import com.nexops.entity.OpsTicketComment;
import com.nexops.mapper.OpsKbArticleMapper;
import com.nexops.mapper.OpsTicketCommentMapper;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.security.LoginUser;
import com.nexops.security.SecurityUtils;
import com.nexops.service.OpsKbService;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsKbServiceImpl implements OpsKbService {

    private final OpsKbArticleMapper kbMapper;
    private final OpsTicketMapper ticketMapper;
    private final OpsTicketCommentMapper commentMapper;

    @Override
    public PageResult<OpsKbArticle> page(long current, long size, String keyword, String category) {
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
        return PageResult.of(kbMapper.selectPage(new Page<>(current, size), qw));
    }

    @Override
    public OpsKbArticle detail(Long id) {
        OpsKbArticle article = kbMapper.selectById(id);
        if (article == null) {
            throw new BusinessException("知识库文档不存在");
        }
        article.setViewCount((article.getViewCount() == null ? 0 : article.getViewCount()) + 1);
        kbMapper.updateById(article);
        return article;
    }

    @Override
    public OpsKbArticle create(OpsKbArticle req) {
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
        return req;
    }

    @Override
    public OpsKbArticle update(Long id, OpsKbArticle req) {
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
        return existing;
    }

    @Override
    public void delete(Long id) {
        kbMapper.deleteById(id);
    }

    @Override
    public OpsKbArticle createFromTicket(Long ticketId) {
        OpsTicket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        OpsKbArticle existed = kbMapper.selectOne(new LambdaQueryWrapper<OpsKbArticle>()
                .eq(OpsKbArticle::getSourceTicketId, ticketId));
        if (existed != null) {
            return existed;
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
        return article;
    }

    @Override
    public OpsKbArticle importFile(MultipartFile file, String title, String category, String tags) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择要上传的文档文件");
        }
        String originalName = file.getOriginalFilename();
        if (!StringUtils.hasText(originalName) || !originalName.contains(".")) {
            throw new BusinessException(400, "无法识别文件后缀，仅支持 .md / .txt / .pdf");
        }
        int dotIdx = originalName.lastIndexOf('.');
        String baseName = originalName.substring(0, dotIdx).trim();
        String ext = originalName.substring(dotIdx + 1).toLowerCase(Locale.ROOT);
        if (!"md".equals(ext) && !"txt".equals(ext) && !"pdf".equals(ext)) {
            throw new BusinessException(400, "不支持的文件格式 ." + ext + "，仅支持 .md / .txt / .pdf");
        }

        String parsedText;
        try {
            if ("pdf".equals(ext)) {
                try (InputStream is = file.getInputStream();
                     PDDocument doc = PDDocument.load(is)) {
                    PDFTextStripper stripper = new PDFTextStripper();
                    parsedText = stripper.getText(doc);
                }
            } else {
                parsedText = new String(file.getBytes(), StandardCharsets.UTF_8);
                if (parsedText.startsWith("\uFEFF")) {
                    parsedText = parsedText.substring(1);
                }
            }
        } catch (Exception e) {
            throw new BusinessException(400, "文档解析失败: " + e.getMessage());
        }

        if (!StringUtils.hasText(parsedText)) {
            throw new BusinessException(400, "文档内容为空或无法提取有效文本（扫描版图片 PDF 暂不支持 OCR）");
        }

        // Normalize whitespace and prevent oversized payload
        String cleaned = parsedText.replace("\r\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();
        if (cleaned.length() > 50000) {
            cleaned = cleaned.substring(0, 50000) + "\n\n...(文档过长，已自动截断至 50,000 字符)";
        }

        String formatTag = ext.toUpperCase(Locale.ROOT);
        String finalTags = StringUtils.hasText(tags) ? tags.trim() : "";
        if (!finalTags.toUpperCase(Locale.ROOT).contains(formatTag)) {
            finalTags = finalTags.isEmpty() ? formatTag + ",文档导入" : finalTags + "," + formatTag;
        }

        LoginUser user = SecurityUtils.getCurrentUser();
        OpsKbArticle article = new OpsKbArticle();
        article.setTitle(StringUtils.hasText(title) ? title.trim() : baseName);
        article.setCategory(StringUtils.hasText(category) ? category : "INCIDENT");
        article.setTags(finalTags);
        article.setContent(cleaned);
        article.setAuthorId(user.getUserId());
        article.setAuthorName(user.getUser().getNickname());
        article.setViewCount(0);
        article.setCreateTime(LocalDateTime.now());
        article.setUpdateTime(LocalDateTime.now());
        kbMapper.insert(article);
        return article;
    }

    @Override
    public Map<String, Object> importFiles(List<MultipartFile> files, String category, String tags) {
        if (files == null || files.isEmpty()) {
            throw new BusinessException(400, "请至少选择 1 个文档文件");
        }
        if (files.size() > 5) {
            throw new BusinessException(400, "单次最多同时上传 5 个文档");
        }
        List<OpsKbArticle> imported = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = file != null && file.getOriginalFilename() != null ? file.getOriginalFilename() : "未知文件";
            try {
                OpsKbArticle article = importFile(file, null, category, tags);
                imported.add(article);
            } catch (Exception e) {
                errors.add(name + ": " + e.getMessage());
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", files.size());
        result.put("successCount", imported.size());
        result.put("failCount", errors.size());
        result.put("articles", imported);
        result.put("errors", errors);
        return result;
    }
}
