package com.nexops.controller;

import com.nexops.audit.AuditLog;
import com.nexops.common.PageResult;
import com.nexops.common.Result;
import com.nexops.entity.OpsOncallSchedule;
import com.nexops.service.OpsOncallService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "运维值班排班表")
@RestController
@RequestMapping("/api/oncall")
@RequiredArgsConstructor
public class OpsOncallController {

    private final OpsOncallService oncallService;

    @Operation(summary = "分页查询排班表（支持日期区间和值班人姓名筛选）")
    @PreAuthorize("hasAuthority('oncall:list')")
    @GetMapping
    public Result<PageResult<OpsOncallSchedule>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String keyword) {
        return Result.ok(oncallService.page(current, size, startDate, endDate, keyword));
    }

    @Operation(summary = "查询今日值班信息")
    @GetMapping("/today")
    public Result<OpsOncallSchedule> today() {
        return Result.ok(oncallService.today());
    }

    @Operation(summary = "新增排班（校验日期不重复、主备不同人，自动带出手机号）")
    @PreAuthorize("hasAuthority('oncall:edit')")
    @AuditLog(module = "运维值班", action = "新增排班")
    @PostMapping
    public Result<OpsOncallSchedule> create(@RequestBody OpsOncallSchedule req) {
        return Result.ok(oncallService.create(req));
    }

    @Operation(summary = "编辑排班")
    @PreAuthorize("hasAuthority('oncall:edit')")
    @AuditLog(module = "运维值班", action = "编辑排班")
    @PutMapping("/{id}")
    public Result<OpsOncallSchedule> update(@PathVariable Long id, @RequestBody OpsOncallSchedule req) {
        return Result.ok(oncallService.update(id, req));
    }

    @Operation(summary = "删除排班（逻辑删除）")
    @PreAuthorize("hasAuthority('oncall:edit')")
    @AuditLog(module = "运维值班", action = "删除排班")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        oncallService.delete(id);
        return Result.ok();
    }
}
