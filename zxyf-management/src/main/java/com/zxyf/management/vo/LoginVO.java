package com.zxyf.management.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录成功响应数据：id、username、name、token（不返回密码）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO {

    private Long id;

    private String username;

    private String name;

    private String token;
}
