package com.zxyf.management.aspect;

import com.zxyf.management.annotation.Log;
import com.zxyf.management.entity.OperateLog;
import com.zxyf.management.mapper.OperateLogMapper;
import com.zxyf.management.security.JwtPayload;
import com.zxyf.management.security.LoginInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 操作日志切面：拦截标注了 {@link Log} 的 Controller 写操作方法，在方法执行前后采集日志并入库。
 *
 * <ul>
 *   <li>切面位于 Controller 外层：业务 Service 的事务在 Controller 返回前已提交/回滚，日志在之后写入；</li>
 *   <li>当前操作人取自请求属性 {@link LoginInterceptor#CURRENT_USER_ATTRIBUTE} 中的 {@link JwtPayload#id()}；</li>
 *   <li>正常返回记录返回值 toString（如 {@code Result(code=1, msg=success, data=null)}）；</li>
 *   <li>方法抛出异常（含业务校验异常 BizException，Controller 不捕获时）记录 {@code "异常: " + 异常信息} 后继续抛出；</li>
 *   <li>methodParams/returnValue 入库前截断到 2000 字符；日志入库失败只打印 warn，绝不影响主业务响应。</li>
 * </ul>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperateLogAspect {

    /** methodParams / returnValue 入库最大长度 */
    static final int MAX_TEXT_LENGTH = 2000;

    /** 兜底脱敏：任何对象 toString 中的 password=xxx 字段都不写入日志明文 */
    private static final Pattern PASSWORD_PATTERN =
            Pattern.compile("(?i)(password\\s*=\\s*)([^,)\\]}]*)");

    private final OperateLogMapper operateLogMapper;

    @Around("@annotation(com.zxyf.management.annotation.Log)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long startNanos = System.nanoTime();
        String methodParams = truncate(maskSensitive(Arrays.toString(joinPoint.getArgs())));
        String returnValue = null;
        try {
            Object result = joinPoint.proceed();
            returnValue = truncate(String.valueOf(result));
            return result;
        } catch (Throwable ex) {
            // 记录异常信息后继续抛出，交由 GlobalExceptionHandler 统一转换为 code=0 响应
            returnValue = truncate("异常: " + ex.getMessage());
            throw ex;
        } finally {
            long costTime = (System.nanoTime() - startNanos) / 1_000_000L;
            try {
                saveLog(joinPoint, methodParams, returnValue, costTime);
            } catch (Exception ex) {
                // 日志入库异常必须吞掉并 warn，不能影响主业务响应
                log.warn("操作日志入库失败：class={}, method={}, error={}",
                        joinPoint.getSignature().getDeclaringTypeName(),
                        joinPoint.getSignature().getName(), ex.getMessage(), ex);
            }
        }
    }

    private void saveLog(ProceedingJoinPoint joinPoint, String methodParams, String returnValue, long costTime) {
        OperateLog entity = new OperateLog();
        entity.setOperateEmpId(currentEmpId());
        entity.setOperateTime(LocalDateTime.now());
        entity.setClassName(joinPoint.getSignature().getDeclaringTypeName());
        entity.setMethodName(joinPoint.getSignature().getName());
        entity.setMethodParams(methodParams);
        entity.setReturnValue(returnValue);
        entity.setCostTime(costTime);
        operateLogMapper.insert(entity);
    }

    /**
     * 从当前请求属性中取出登录拦截器写入的 JwtPayload.id()；非请求上下文（如直接调用）返回 null。
     */
    private Long currentEmpId() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return null;
        }
        HttpServletRequest request = servletAttributes.getRequest();
        Object currentUser = request.getAttribute(LoginInterceptor.CURRENT_USER_ATTRIBUTE);
        if (currentUser instanceof JwtPayload payload) {
            return payload.id();
        }
        return null;
    }

    /**
     * 截断到 2000 字符（超长直接保留前 2000 个字符）。
     */
    static String truncate(String value) {
        if (value == null || value.length() <= MAX_TEXT_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_TEXT_LENGTH);
    }

    /**
     * 脱敏：把日志文本中的 password=xxx 替换为 password=******。
     * EmpRequest 的 password 已用 @ToString.Exclude 排除，这里作为对后续 DTO 的兜底保护。
     */
    static String maskSensitive(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return PASSWORD_PATTERN.matcher(value).replaceAll("$1******");
    }
}
