package com.nexops.controller;

import com.nexops.common.Result;
import com.nexops.service.SystemMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "系统运行监控")
@RestController
@RequestMapping("/api/system/monitor")
@RequiredArgsConstructor
public class SystemMonitorController {

    private final SystemMonitorService monitorService;

    @Operation(summary = "获取 JVM、线程池、连接池及缓存实时运行指标")
    @PreAuthorize("hasAuthority('sys:monitor:view')")
    @GetMapping("/metrics")
    public Result<Map<String, Object>> metrics() {
        return Result.ok(monitorService.getRuntimeMetrics());
    }
}
