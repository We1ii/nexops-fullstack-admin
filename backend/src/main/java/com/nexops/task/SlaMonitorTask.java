package com.nexops.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexops.entity.OpsTicket;
import com.nexops.mapper.OpsTicketMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SlaMonitorTask {

    private final OpsTicketMapper ticketMapper;

    @Scheduled(fixedRate = 60000)
    public void scanOverdueTickets() {
        List<OpsTicket> activeTickets = ticketMapper.selectList(
                new LambdaQueryWrapper<OpsTicket>()
                        .in(OpsTicket::getStatus, Arrays.asList("OPEN", "IN_PROGRESS")));
        LocalDateTime now = LocalDateTime.now();
        int marked = 0;
        for (OpsTicket t : activeTickets) {
            if (t.getCreateTime() == null) continue;
            int sla = t.getSlaHours() != null ? t.getSlaHours() : 24;
            boolean isOverdue = t.getCreateTime().plusHours(sla).isBefore(now);
            int expected = isOverdue ? 1 : 0;
            if (t.getOverdue() == null || t.getOverdue() != expected) {
                t.setOverdue(expected);
                ticketMapper.updateById(t);
                if (expected == 1) marked++;
            }
        }
        if (marked > 0) {
            log.info("SLA Monitor marked {} ticket(s) as overdue.", marked);
        }
    }
}
