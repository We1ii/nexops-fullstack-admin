package com.nexops.controller;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.AssetActionRequest;
import com.nexops.dto.AssetExcelRow;
import com.nexops.dto.AssetSaveRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.OpsAssetLog;
import com.nexops.entity.SysUser;
import com.nexops.mapper.OpsAssetLogMapper;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.SysUserMapper;
import com.nexops.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Tag(name = "IT 资产管理")
@RestController
@RequestMapping("/api/assets")
@RequiredArgsConstructor
public class OpsAssetController {

    private final OpsAssetMapper assetMapper;
    private final OpsAssetLogMapper assetLogMapper;
    private final SysUserMapper userMapper;

    @Operation(summary = "分页查询资产（支持 scope=mine 查看我名下资产）")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping
    public Result<PageResult<OpsAsset>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String scope) {

        LambdaQueryWrapper<OpsAsset> qw = buildQuery(keyword, category, status);
        com.nexops.security.LoginUser currentUser = SecurityUtils.getCurrentUser();
        if ("SELF".equals(currentUser.getDataScope()) || "mine".equals(scope)) {
            qw.eq(OpsAsset::getOwnerId, currentUser.getUserId());
        } else if ("DEPT".equals(currentUser.getDataScope()) && StringUtils.hasText(currentUser.getUser().getDepartment())) {
            qw.eq(OpsAsset::getDepartment, currentUser.getUser().getDepartment());
        }
        Page<OpsAsset> page = assetMapper.selectPage(new Page<>(current, size), qw);
        return Result.ok(PageResult.of(page));
    }

    @Operation(summary = "获取资产下拉列表（供工单关联使用）")
    @GetMapping("/options")
    public Result<List<OpsAsset>> options() {
        List<OpsAsset> list = assetMapper.selectList(new LambdaQueryWrapper<OpsAsset>()
                .ne(OpsAsset::getStatus, "SCRAPPED")
                .orderByAsc(OpsAsset::getAssetCode));
        return Result.ok(list);
    }

    @Operation(summary = "新增资产")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "新增资产")
    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<OpsAsset> create(@Valid @RequestBody AssetSaveRequest req) {
        Long exists = assetMapper.selectCount(new LambdaQueryWrapper<OpsAsset>()
                .eq(OpsAsset::getAssetCode, req.getAssetCode()));
        if (exists > 0) {
            throw new BusinessException("资产编号已存在: " + req.getAssetCode());
        }
        OpsAsset asset = new OpsAsset();
        applyFields(asset, req);
        asset.setVersion(0);
        asset.setCreateTime(LocalDateTime.now());
        asset.setUpdateTime(LocalDateTime.now());
        assetMapper.insert(asset);

        writeAssetLog(asset, "PURCHASE", null, asset.getStatus(), null, asset.getOwnerName(),
                SecurityUtils.getCurrentUser().getUser().getNickname(), null, "资产入库登记");
        return Result.ok(asset);
    }

    @Operation(summary = "查看资产全生命周期流转履历")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping("/{id}/logs")
    public Result<List<OpsAssetLog>> logs(@PathVariable Long id) {
        List<OpsAssetLog> logs = assetLogMapper.selectList(new LambdaQueryWrapper<OpsAssetLog>()
                .eq(OpsAssetLog::getAssetId, id)
                .orderByDesc(OpsAssetLog::getId));
        return Result.ok(logs);
    }

    @Operation(summary = "资产状态流转（领用/归还/送修/修复/报废，含乐观锁）")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "资产状态流转")
    @PostMapping("/{id}/action")
    @Transactional(rollbackFor = Exception.class)
    public Result<OpsAsset> action(@PathVariable Long id, @Valid @RequestBody AssetActionRequest req) {
        OpsAsset asset = assetMapper.selectById(id);
        if (asset == null) {
            throw new BusinessException("资产不存在");
        }
        if ("SCRAPPED".equals(asset.getStatus())) {
            throw new BusinessException("已报废资产不可再流转");
        }

        String fromStatus = asset.getStatus();
        String fromOwner = asset.getOwnerName();
        String actionType = req.getActionType();

        switch (actionType) {
            case "ASSIGN":
                if (!"IDLE".equals(fromStatus)) {
                    throw new BusinessException("仅闲置状态的资产允许领用出库");
                }
                if (req.getTargetOwnerId() == null) {
                    throw new BusinessException("领用出库必须指定领用人");
                }
                SysUser owner = userMapper.selectById(req.getTargetOwnerId());
                if (owner == null) {
                    throw new BusinessException("领用人不存在");
                }
                asset.setStatus("IN_USE");
                asset.setOwnerId(owner.getId());
                asset.setOwnerName(owner.getNickname());
                if (StringUtils.hasText(owner.getDepartment())) {
                    asset.setDepartment(owner.getDepartment());
                }
                break;
            case "RETURN":
                if (!"IN_USE".equals(fromStatus)) {
                    throw new BusinessException("仅使用中的资产允许归还入库");
                }
                asset.setStatus("IDLE");
                asset.setOwnerId(null);
                asset.setOwnerName(null);
                break;
            case "REPAIR":
                asset.setStatus("MAINTENANCE");
                break;
            case "FINISH_REPAIR":
                if (!"MAINTENANCE".equals(fromStatus)) {
                    throw new BusinessException("仅维修中的资产允许标记修复完成");
                }
                asset.setStatus(asset.getOwnerId() != null ? "IN_USE" : "IDLE");
                break;
            case "SCRAP":
                asset.setStatus("SCRAPPED");
                asset.setOwnerId(null);
                asset.setOwnerName(null);
                break;
            default:
                throw new BusinessException("不支持的资产流转类型: " + actionType);
        }

        if (StringUtils.hasText(req.getTargetLocation())) {
            asset.setLocation(req.getTargetLocation());
        }
        asset.setUpdateTime(LocalDateTime.now());

        int updated = assetMapper.updateById(asset);
        if (updated == 0) {
            throw new BusinessException("该资产正在被他人并发操作，请刷新后重试");
        }

        writeAssetLog(asset, actionType, fromStatus, asset.getStatus(), fromOwner, asset.getOwnerName(),
                SecurityUtils.getCurrentUser().getUser().getNickname(), null, req.getRemark());
        return Result.ok(asset);
    }

    private void writeAssetLog(OpsAsset asset, String actionType, String fromStatus, String toStatus,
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

    @Operation(summary = "更新资产")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "更新资产")
    @PutMapping("/{id}")
    public Result<OpsAsset> update(@PathVariable Long id, @Valid @RequestBody AssetSaveRequest req) {
        OpsAsset asset = assetMapper.selectById(id);
        if (asset == null) {
            throw new BusinessException("资产不存在");
        }
        applyFields(asset, req);
        asset.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(asset);
        return Result.ok(asset);
    }

    @Operation(summary = "删除资产")
    @PreAuthorize("hasAuthority('asset:delete')")
    @AuditLog(module = "资产管理", action = "删除资产")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        assetMapper.deleteById(id);
        return Result.ok();
    }

    @Operation(summary = "下载 EasyExcel 资产批量导入模板 (.xlsx)")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping("/import-template")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        List<AssetExcelRow> sample = Collections.singletonList(
                new AssetExcelRow("LAP-2026-888", "研发备用笔记本", "LAPTOP",
                        "Lenovo ThinkPad T14", "SN-LN-90001", "总部 10F 资产库",
                        "产品研发部", "9999.00", "示例行，导入时请修改编号"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out, AssetExcelRow.class).sheet("资产导入模板").doWrite(sample);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"nexops-asset-template.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(out.toByteArray());
    }

    @Operation(summary = "EasyExcel 批量导入资产（逐行校验并返回明细报告）")
    @PreAuthorize("hasAuthority('asset:edit')")
    @AuditLog(module = "资产管理", action = "Excel 批量导入资产")
    @PostMapping("/import")
    public Result<Map<String, Object>> importExcel(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传 Excel 文件");
        }
        Set<String> validCategories = new HashSet<>(Arrays.asList("SERVER", "LAPTOP", "NETWORK", "MONITOR", "LICENSE"));
        List<AssetExcelRow> rows;
        try {
            rows = EasyExcel.read(file.getInputStream()).head(AssetExcelRow.class).sheet().doReadSync();
        } catch (Exception e) {
            throw new BusinessException("Excel 解析失败，请使用标准模板: " + e.getMessage());
        }

        int successCount = 0;
        List<String> errors = new ArrayList<>();
        Set<String> seenCodes = new HashSet<>();
        String operator = SecurityUtils.getCurrentUser().getUser().getNickname();

        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2; // Excel row index (row 1 is header)
            AssetExcelRow r = rows.get(i);
            if (r == null || (!StringUtils.hasText(r.getAssetCode()) && !StringUtils.hasText(r.getAssetName()))) {
                continue;
            }
            String code = r.getAssetCode() != null ? r.getAssetCode().trim() : "";
            String name = r.getAssetName() != null ? r.getAssetName().trim() : "";
            String cat = r.getCategory() != null ? r.getCategory().trim().toUpperCase() : "";

            if (!StringUtils.hasText(code) || !StringUtils.hasText(name)) {
                errors.add("第 " + rowNum + " 行：资产编号和资产名称为必填项");
                continue;
            }
            if (!validCategories.contains(cat)) {
                errors.add("第 " + rowNum + " 行：资产分类 [" + cat + "] 无效，仅支持 SERVER/LAPTOP/NETWORK/MONITOR/LICENSE");
                continue;
            }
            if (!seenCodes.add(code)) {
                errors.add("第 " + rowNum + " 行：资产编号 [" + code + "] 在文件内重复");
                continue;
            }
            Long exists = assetMapper.selectCount(new LambdaQueryWrapper<OpsAsset>().eq(OpsAsset::getAssetCode, code));
            if (exists > 0) {
                errors.add("第 " + rowNum + " 行：资产编号 [" + code + "] 数据库已存在");
                continue;
            }

            BigDecimal price = null;
            if (StringUtils.hasText(r.getPurchasePrice())) {
                try {
                    price = new BigDecimal(r.getPurchasePrice().trim());
                } catch (NumberFormatException ex) {
                    errors.add("第 " + rowNum + " 行：采购金额格式不正确");
                    continue;
                }
            }

            OpsAsset asset = new OpsAsset();
            asset.setAssetCode(code);
            asset.setAssetName(name);
            asset.setCategory(cat);
            asset.setBrandModel(r.getBrandModel());
            asset.setSerialNumber(r.getSerialNumber());
            asset.setLocation(r.getLocation());
            asset.setDepartment(r.getDepartment());
            asset.setPurchasePrice(price);
            asset.setRemark(r.getRemark());
            asset.setStatus("IDLE");
            asset.setVersion(0);
            asset.setCreateTime(LocalDateTime.now());
            asset.setUpdateTime(LocalDateTime.now());
            assetMapper.insert(asset);

            writeAssetLog(asset, "PURCHASE", null, "IDLE", null, null, operator, null, "Excel 批量导入入库");
            successCount++;
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("total", successCount + errors.size());
        report.put("successCount", successCount);
        report.put("failCount", errors.size());
        report.put("errors", errors);
        return Result.ok(report);
    }

    @Operation(summary = "导出资产清单 CSV")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {
        List<OpsAsset> list = assetMapper.selectList(buildQuery(keyword, category, status));
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // UTF-8 BOM for Excel compatibility
        sb.append("资产编号,资产名称,分类,品牌型号,序列号,存放位置,状态,负责人,部门,采购日期,采购金额\n");
        for (OpsAsset a : list) {
            sb.append(csv(a.getAssetCode())).append(',')
              .append(csv(a.getAssetName())).append(',')
              .append(csv(a.getCategory())).append(',')
              .append(csv(a.getBrandModel())).append(',')
              .append(csv(a.getSerialNumber())).append(',')
              .append(csv(a.getLocation())).append(',')
              .append(csv(a.getStatus())).append(',')
              .append(csv(a.getOwnerName())).append(',')
              .append(csv(a.getDepartment())).append(',')
              .append(csv(a.getPurchaseDate() != null ? a.getPurchaseDate().toString() : "")).append(',')
              .append(csv(a.getPurchasePrice() != null ? a.getPurchasePrice().toPlainString() : ""))
              .append('\n');
        }
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"nexops-assets.csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(bytes);
    }

    private LambdaQueryWrapper<OpsAsset> buildQuery(String keyword, String category, String status) {
        LambdaQueryWrapper<OpsAsset> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(OpsAsset::getAssetCode, keyword)
                    .or().like(OpsAsset::getAssetName, keyword)
                    .or().like(OpsAsset::getBrandModel, keyword)
                    .or().like(OpsAsset::getOwnerName, keyword));
        }
        if (StringUtils.hasText(category)) {
            qw.eq(OpsAsset::getCategory, category);
        }
        if (StringUtils.hasText(status)) {
            qw.eq(OpsAsset::getStatus, status);
        }
        qw.orderByDesc(OpsAsset::getId);
        return qw;
    }

    private void applyFields(OpsAsset asset, AssetSaveRequest req) {
        asset.setAssetCode(req.getAssetCode());
        asset.setAssetName(req.getAssetName());
        asset.setCategory(req.getCategory());
        asset.setBrandModel(req.getBrandModel());
        asset.setSerialNumber(req.getSerialNumber());
        asset.setLocation(req.getLocation());
        asset.setStatus(StringUtils.hasText(req.getStatus()) ? req.getStatus() : "IDLE");
        asset.setDepartment(req.getDepartment());
        asset.setPurchaseDate(req.getPurchaseDate());
        asset.setPurchasePrice(req.getPurchasePrice());
        asset.setRemark(req.getRemark());
        if (req.getOwnerId() != null) {
            SysUser owner = userMapper.selectById(req.getOwnerId());
            if (owner != null) {
                asset.setOwnerId(owner.getId());
                asset.setOwnerName(owner.getNickname());
            }
        } else {
            asset.setOwnerId(null);
            asset.setOwnerName(null);
        }
    }

    private String csv(String v) {
        if (v == null) return "";
        String escaped = v.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
