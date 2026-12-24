package com.nexops.event;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.entity.OpsServiceProbe;
import com.nexops.entity.OpsTicket;
import com.nexops.lock.DistributedLockService;
import com.nexops.mapper.OpsTicketMapper;
import com.nexops.service.NoticeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.UUID;

/**
 * Asynchronous event listeners decoupled from OpsServiceProbeServiceImpl.
 * Multiple independent subscribers react to ProbeDownEvent without blocking the probe thread.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProbeDownEventListener {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final NoticeService noticeService;
    private final OpsTicketMapper ticketMapper;
    private final DistributedLockService lockService;

    /**
     * Subscriber 1: Push real-time WebSocket + DB alert notice to admin.
     */
    @Async("nexopsAsyncExecutor")
    @EventListener
    public void onProbeDownSendNotice(ProbeDownEvent event) {
        OpsServiceProbe probe = event.getProbe();
        try {
            noticeService.sendNotice(
                    1L,
                    "服务健康拨测告警：" + probe.getServiceName(),
                    "[" + probe.getEnv() + "] " + probe.getTargetUrl() + " 探测失败，原因：" + probe.getLastError(),
                    "ALERT",
                    null
            );
        } catch (Exception e) {
            log.warn("Failed to send probe-down notice for {}: {}", probe.getServiceName(), e.getMessage());
        }
    }

    /**
     * Subscriber 2: For PROD services, auto-create an URGENT incident ticket with
     * distributed lock idempotency so repeated probe failures do not flood duplicate tickets.
     */
    @Async("nexopsAsyncExecutor")
    @EventListener
    public void onProdProbeDownAutoCreateTicket(ProbeDownEvent event) {
        OpsServiceProbe probe = event.getProbe();
        if (!"PROD".equalsIgnoreCase(probe.getEnv())) {
            return;
        }
        String lockKey = "probe:auto-ticket:" + probe.getId();
        String token = UUID.randomUUID().toString();
        // Acquire a short mutex so concurrent probe events for the same service don't race
        if (!lockService.tryLock(lockKey, token, 30)) {
            return;
        }
        try {
            String titlePrefix = "[拨测告警] " + probe.getServiceName() + " 服务异常";
            Long existingOpen = ticketMapper.selectCount(
                    new LambdaQueryWrapper<OpsTicket>()
                            .eq(OpsTicket::getTitle, titlePrefix)
                            .in(OpsTicket::getStatus, Arrays.asList("OPEN", "IN_PROGRESS")));
            if (existingOpen != null && existingOpen > 0) {
                log.info("Active alert ticket already exists for [{}], skipping auto-create.", probe.getServiceName());
                return;
            }

            OpsTicket ticket = new OpsTicket();
            ticket.setTicketNo("INC-" + LocalDateTime.now().format(NO_FMT) + "-" + probe.getId());
            ticket.setTitle(titlePrefix);
            ticket.setDescription("生产环境服务拨测失败，请立即排查。\n"
                    + "服务名称：" + probe.getServiceName() + "\n"
                    + "探测地址：" + probe.getTargetUrl() + "\n"
                    + "失败原因：" + probe.getLastError() + "\n"
                    + "响应耗时：" + probe.getLastLatencyMs() + " ms");
            ticket.setCategory("INCIDENT");
            ticket.setPriority("URGENT");
            ticket.setStatus("OPEN");
            ticket.setRequesterId(1L);
            ticket.setRequesterName("NexOps 监控中心");
            ticket.setSlaHours(4);
            ticket.setOverdue(0);
            ticket.setDeleted(0);
            ticket.setCreateTime(LocalDateTime.now());
            ticket.setUpdateTime(LocalDateTime.now());
            ticketMapper.insert(ticket);
            log.info("Auto-created URGENT incident ticket [{}] for PROD probe [{}].",
                    ticket.getTicketNo(), probe.getServiceName());
        } catch (Exception e) {
            log.warn("Failed to auto-create ticket for probe {}: {}", probe.getServiceName(), e.getMessage());
        } finally {
            lockService.unlock(lockKey, token);
        }
    }
}
