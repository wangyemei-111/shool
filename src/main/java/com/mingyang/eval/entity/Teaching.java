package com.mingyang.eval.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("teaching")
public class Teaching {
    private Long id;
    private Long termId;
    private Long classId;
    private Long teacherId;
    private String courseName;
    private Integer status;
}
