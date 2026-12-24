package com.zxyf.management.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zxyf.management.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录校验拦截器：读取请求头 token，校验通过后把载荷写入 request 属性 currentUser。
 * 未携带或校验失败时直接响应 HTTP 401 与统一 JSON 结果。
 */
@Component
@RequiredArgsConstructor
public class LoginInterceptor implements HandlerInterceptor {

    /** 接口文档约定的请求头名称 */
    public static final String TOKEN_HEADER = "token";

    /** 校验通过后写入 request 的载荷属性名，供后续业务扩展使用 */
    public static final String CURRENT_USER_ATTRIBUTE = "currentUser";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 同源部署不需要 CORS，但保留对预检请求的放行，便于以后前后端分离部署
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        try {
            JwtPayload payload = jwtUtil.parse(request.getHeader(TOKEN_HEADER));
            request.setAttribute(CURRENT_USER_ATTRIBUTE, payload);
            return true;
        } catch (JwtException ex) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(objectMapper.writeValueAsString(Result.error(ex.getMessage())));
            return false;
        }
    }
}
