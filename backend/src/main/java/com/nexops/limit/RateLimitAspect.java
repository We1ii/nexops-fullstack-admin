package com.nexops.limit;

import com.nexops.common.BusinessException;
import com.nexops.security.SecurityUtils;
import com.nexops.service.CacheService;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final CacheService cacheService;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint pjp, RateLimit rateLimit) throws Throwable {
        String identity = SecurityUtils.getCurrentUsernameOrAnonymous();
        if ("anonymous".equals(identity)) {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest req = attrs.getRequest();
                identity = req.getRemoteAddr();
            }
        }
        String key = "nexops:rl:" + rateLimit.keyPrefix() + ":" + identity;
        long count = cacheService.increment(key, rateLimit.seconds());
        if (count > rateLimit.maxCount()) {
            throw new BusinessException(429, rateLimit.message());
        }
        return pjp.proceed();
    }
}
