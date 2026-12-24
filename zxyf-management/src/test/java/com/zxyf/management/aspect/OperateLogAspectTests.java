package com.zxyf.management.aspect;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 操作日志切面文本截断工具单元测试（不启动 Spring 上下文）。
 * methodParams 与 returnValue 共用同一截断规则：超过 2000 字符保留前 2000 字符。
 */
class OperateLogAspectTests {

    @Test
    void truncateKeepsShortTextAndCutsLongTextTo2000Chars() {
        assertThat(OperateLogAspect.truncate("abc")).isEqualTo("abc");
        assertThat(OperateLogAspect.truncate("")).isEmpty();
        String exactly2000 = "x".repeat(2000);
        assertThat(OperateLogAspect.truncate(exactly2000)).isEqualTo(exactly2000);
        assertThat(OperateLogAspect.truncate(exactly2000)).hasSize(2000);

        String over2000 = "y".repeat(2001);
        String truncated = OperateLogAspect.truncate(over2000);
        assertThat(truncated).hasSize(2000);
        assertThat(truncated).isEqualTo("y".repeat(2000));

        String longChinese = "异".repeat(2500);
        assertThat(OperateLogAspect.truncate(longChinese)).hasSize(2000);
        assertThat(OperateLogAspect.truncate(longChinese)).isEqualTo("异".repeat(2000));
    }

    @Test
    void truncateKeepsNullAsNull() {
        assertThat(OperateLogAspect.truncate(null)).isNull();
    }

    @Test
    void maskSensitiveHidesPasswordsInPlainText() {
        assertThat(OperateLogAspect.maskSensitive(
                "[EmpRequest(id=2, username=zhangwuji, password=123456, name=张无忌)]"))
                .isEqualTo("[EmpRequest(id=2, username=zhangwuji, password=******, name=张无忌)]");
        assertThat(OperateLogAspect.maskSensitive(
                "[EmpRequest(id=null, username=a, PASSWORD=secret, name=测试)]"))
                .contains("PASSWORD=******").doesNotContain("secret");
        assertThat(OperateLogAspect.maskSensitive("[Dept(id=1, name=教研部)]"))
                .isEqualTo("[Dept(id=1, name=教研部)]");
        assertThat(OperateLogAspect.maskSensitive(null)).isNull();
        assertThat(OperateLogAspect.maskSensitive("")).isEmpty();
    }
}
