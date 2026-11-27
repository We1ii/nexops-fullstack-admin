package com.nexops.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexops.entity.SysAuditLog;
import com.nexops.mapper.SysAuditLogMapper;
import com.nexops.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditLogAspect {

    private final SysAuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        long start = System.currentTimeMillis();
        SysAuditLog record = new SysAuditLog();
        record.setModule(auditLog.module());
        record.setAction(auditLog.action());
        record.setUsername(SecurityUtils.getCurrentUsernameOrAnonymous());
        record.setCreateTime(LocalDateTime.now());

        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest req = attrs.getRequest();
            record.setMethod(req.getMethod());
            record.setRequestUri(req.getRequestURI());
            record.setIpAddress(resolveIp(req));
        }

        try {
            List<Object> safeArgs = Arrays.stream(joinPoint.getArgs())
                    .filter(arg -> !(arg instanceof HttpServletRequest) && !(arg instanceof HttpServletResponse))
                    .collect(Collectors.toList());
            String json = objectMapper.writeValueAsString(safeArgs);
            json = json.replaceAll("\"password\"\\s*:\\s*\"[^\"]*\"", "\"password\":\"***\"");
            record.setRequestParams(json.length() > 950 ? json.substring(0, 950) + "..." : json);
        } catch (Exception ignored) {
            record.setRequestParams("[]");
        }

        try {
            Object result = joinPoint.proceed();
            record.setStatus(1);
            // Refresh username in case login succeeded during invocation
            String afterUser = SecurityUtils.getCurrentUsernameOrAnonymous();
            if (!"anonymous".equals(afterUser)) {
                record.setUsername(afterUser);
            }
            return result;
        } catch (Throwable ex) {
            record.setStatus(0);
            String msg = ex.getMessage();
            record.setErrorMsg(msg != null && msg.length() > 480 ? msg.substring(0, 480) : msg);
            throw ex;
        } finally {
            record.setCostMs(System.currentTimeMillis() - start);
            try {
                auditLogMapper.insert(record);
            } catch (Exception e) {
                log.warn("Failed to persist audit log: {}", e.getMessage());
            }
        }
    }

    private String resolveIp(HttpServletRequest req) {
        String ip = req.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isEmpty()) {
            return ip.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
