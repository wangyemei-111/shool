package com.mingyang.eval.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public R<Void> handleBiz(BizException e) {
        return R.fail(400, e.getMessage());
    }

    /** 静态资源不存在（典型是浏览器自动请求 /favicon.ico），正常返回 404，不当成接口异常刷日志 */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<R<Void>> handleNoResource(NoResourceFoundException e) {
        log.debug("静态资源不存在: {}", e.getResourcePath());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(R.fail(404, "资源不存在"));
    }

    /** 请求体格式不对（前端字段名写错等），返回 400，不打整段堆栈 */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public R<Void> handleBadBody(Exception e) {
        log.warn("请求体解析失败: {}", e.getMessage());
        return R.fail(400, "请求参数格式不正确");
    }

    @ExceptionHandler(Exception.class)
    public R<Void> handleOther(Exception e) {
        log.error("接口异常", e);
        return R.fail(500, "服务异常，请稍后重试");
    }
}