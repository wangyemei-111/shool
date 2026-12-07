package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sys_class")
public class SysClass {
    private Long id;
    private String grade;
    private String name;
    private Long headTeacherId;
    private Integer status;
}
