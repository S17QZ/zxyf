package com.zxyf.management.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志标注：标注在 Controller 的写操作方法上，由 {@code OperateLogAspect} 记录操作日志。
 * 查询、登录、上传等只读或非业务写操作不标注。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Log {
}
