package com.zxyf.management.config;

import com.zxyf.management.security.LoginInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 登录校验拦截器注册：除登录接口、图片代理读取与错误处理路径外，所有接口都需要请求头 token。
 *
 * <p>{@code /files/**} 由 {@code <img>} 标签直接加载（无法携带 token 请求头），
 * 且对象 Key 含随机 UUID、只允许上传前缀下的安全字符，因此允许匿名读取。</p>
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcAuthConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/login", "/error", "/files/**");
    }
}
