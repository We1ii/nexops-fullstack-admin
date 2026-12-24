package com.nexops.lock;

import com.nexops.common.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class DistributedLockAspect {

    private final DistributedLockService lockService;

    @Around("@annotation(distributedLock)")
    public Object around(ProceedingJoinPoint pjp, DistributedLock distributedLock) throws Throwable {
        String key = distributedLock.key();
        String token = UUID.randomUUID().toString();
        boolean locked = lockService.tryLock(key, token, distributedLock.leaseSeconds());
        if (!locked) {
            if (distributedLock.failFast()) {
                throw new BusinessException(429, distributedLock.message());
            }
            log.debug("Skipped [{}] because distributed lock [{}] is held by another node/thread.",
                    pjp.getSignature().toShortString(), key);
            return null;
        }
        try {
            return pjp.proceed();
        } finally {
            lockService.unlock(key, token);
        }
    }
}
