package com.nexops.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexops.audit.AuditLog;
import com.nexops.common.BusinessException;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.dto.AssetSaveRequest;
import com.nexops.entity.OpsAsset;
import com.nexops.entity.SysUser;
import com.nexops.mapper.OpsAssetMapper;
import com.nexops.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

@Tag(name = "IT 资产管理")
@RestController
@RequestMapping("/api/assets")
@RequiredArgsConstructor
public class OpsAssetController {

    private final OpsAssetMapper assetMapper;
    private final SysUserMapper userMapper;

    @Operation(summary = "分页查询资产")
    @PreAuthorize("hasAuthority('asset:list')")
    @GetMapping
    public Result<PageResult<OpsAsset>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {

        LambdaQueryWrapper<OpsAsset> qw = buildQuery(keyword, category, status);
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
    public Result<OpsAsset> create(@Valid @RequestBody AssetSaveRequest req) {
        Long exists = assetMapper.selectCount(new LambdaQueryWrapper<OpsAsset>()
                .eq(OpsAsset::getAssetCode, req.getAssetCode()));
        if (exists > 0) {
            throw new BusinessException("资产编号已存在: " + req.getAssetCode());
        }
        OpsAsset asset = new OpsAsset();
        applyFields(asset, req);
        asset.setCreateTime(LocalDateTime.now());
        asset.setUpdateTime(LocalDateTime.now());
        assetMapper.insert(asset);
        return Result.ok(asset);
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
