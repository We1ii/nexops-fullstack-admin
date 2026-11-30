package com.nexops.limit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {
    String keyPrefix() default "api";
    int seconds() default 10;
    int maxCount() default 5;
    String message() default "操作过于频繁，请稍后再试";
}
