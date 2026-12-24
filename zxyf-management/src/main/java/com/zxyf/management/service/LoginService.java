package com.zxyf.management.service;

import com.zxyf.management.dto.LoginRequest;
import com.zxyf.management.vo.LoginVO;

/**
 * 员工登录业务接口。
 */
public interface LoginService {

    /**
     * 校验用户名与密码，成功返回员工信息与 JWT 令牌。
     */
    LoginVO login(LoginRequest request);
}
